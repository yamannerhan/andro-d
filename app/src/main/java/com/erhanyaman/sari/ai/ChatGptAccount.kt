package com.erhanyaman.sari.ai

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.erhanyaman.sari.security.SecureStore
import com.erhanyaman.sari.util.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.Signature
import java.security.spec.RSAPublicKeySpec
import java.util.UUID

/**
 * OpenAI'nin resmi "Sign in with ChatGPT" (acik kaynak istemci, ChatGPT plan kullanimi) akisi.
 * - OAuth 2.0 + PKCE (S256), gizli anahtar yok; istemci kimligi ilk girişte OpenAI tarafindan verilir.
 * - Yonlendirme: http://127.0.0.1:1455/auth/callback (uygulama icinde kisa omurlu yerel sunucu).
 * - Istekler: https://api.openai.com/v1/responses (stream=true, store=false).
 * ChatGPT sifresi veya oturum cerezi ASLA istenmez/okunmaz. Plan kullanimi yalnizca uygun Plus/Pro hesaplarda calisir.
 */
class ChatGptAccount(private val context: Context, private val http: OkHttpClient, private val secure: SecureStore, private val logger: Logger) {
    data class Status(val signedIn: Boolean, val email: String = "", val name: String = "", val planUsage: Boolean = false, val message: String = "")

    private val _status = MutableStateFlow(load())
    val status: StateFlow<Status> = _status

    companion object {
        const val AUTHORIZE = "https://auth.openai.com/api/accounts/authorize"
        const val TOKEN = "https://auth.openai.com/api/accounts/oauth/token"
        const val JWKS = "https://auth.openai.com/.well-known/jwks.json"
        const val ISSUER = "https://auth.openai.com"
        const val RESOURCE = "https://api.openai.com/v1"
        const val SCOPES = "openid profile email offline_access resource.invoke chatgpt.tokens.use.direct"
        const val PORT = 1455
        const val REDIRECT = "http://127.0.0.1:$PORT/auth/callback"

        fun b64url(b: ByteArray): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(b)
        private fun unb64(s: String): ByteArray = java.util.Base64.getUrlDecoder().decode(s.trimEnd('='))

        /** PKCE: dogrulayici ve S256 meydan okumasi. */
        fun challengeOf(verifier: String): String = b64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

        fun authorizeUrl(clientId: String, hostId: String, firstTime: Boolean, state: String, nonce: String, challenge: String): String {
            fun e(s: String) = URLEncoder.encode(s, "UTF-8")
            val q = linkedMapOf(
                "client_id" to clientId, "ext_agent_host_id" to hostId, "response_type" to "code", "redirect_uri" to REDIRECT,
                "scope" to SCOPES, "resource" to RESOURCE, "state" to state, "nonce" to nonce,
                "code_challenge_method" to "S256", "code_challenge" to challenge,
            )
            if (firstTime) q["agent_name_hint"] = "ERHAN AI"
            return AUTHORIZE + "?" + q.entries.joinToString("&") { "${it.key}=${e(it.value)}" }
        }

        fun parseQuery(pathAndQuery: String): Map<String, String> =
            pathAndQuery.substringAfter('?', "").split('&').filter { '=' in it }
                .associate { URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8") }

        /** SSE akisindaki metin parcalarini birlestirir; basarisizlikta Exception. */
        fun collectSse(lines: Sequence<String>): String {
            val sb = StringBuilder()
            var done = false
            for (l in lines) {
                if (!l.startsWith("data:")) continue
                val d = l.removePrefix("data:").trim()
                if (d == "[DONE]") break
                val o = runCatching { JSONObject(d) }.getOrNull() ?: continue
                when (o.optString("type")) {
                    "response.output_text.delta" -> sb.append(o.optString("delta"))
                    "response.completed" -> done = true
                    "response.failed", "error" -> {
                        val err = o.optJSONObject("response")?.optJSONObject("error") ?: o.optJSONObject("error") ?: JSONObject()
                        val code = err.optString("code")
                        throw Exception(when (code) {
                            "subscription_sharing_usage_limit_exceeded" -> "ChatGPT plan kullanım sınırına ulaşıldı. Daha sonra tekrar dene."
                            "subscription_sharing_usage_unavailable" -> "Bu ChatGPT hesabında plan kullanımı yok (Plus veya Pro gerekir)."
                            else -> "ChatGPT hatası: ${err.optString("message", code).take(200)}"
                        })
                    }
                }
            }
            if (!done && sb.isEmpty()) throw Exception("ChatGPT yanıtı tamamlanmadı.")
            return sb.toString().trim()
        }
    }

    private fun load(): Status {
        val t = secure.get("siwc_tokens")?.let { runCatching { JSONObject(it) }.getOrNull() } ?: return Status(false)
        return Status(true, t.optString("email"), t.optString("name"), t.optString("scope").contains("chatgpt.tokens.use.direct"))
    }

    val signedIn: Boolean get() = _status.value.signedIn

    private fun hostId(): String = secure.get("siwc_host_id") ?: UUID.randomUUID().toString().also { secure.put("siwc_host_id", it) }

    /** Tarayicida OpenAI giris sayfasini acar ve yerel geri donus adresini bekler (en fazla 5 dk). */
    suspend fun signIn(): Status = withContext(Dispatchers.IO) {
        val rnd = SecureRandom()
        val verifier = b64url(ByteArray(64).also { rnd.nextBytes(it) })
        val state = b64url(ByteArray(24).also { rnd.nextBytes(it) })
        val nonce = b64url(ByteArray(24).also { rnd.nextBytes(it) })
        val saved = secure.get("siwc_client_id")
        val clientIdForAuth = saved ?: "dynamic_agent_client"
        val server = try { ServerSocket(PORT, 1, InetAddress.getByName("127.0.0.1")) }
            catch (e: Exception) { return@withContext fail("Yerel giriş portu ($PORT) açılamadı: ${e.message}") }
        server.soTimeout = 5 * 60_000
        val url = authorizeUrl(clientIdForAuth, hostId(), saved == null, state, nonce, challengeOf(verifier))
        withContext(Dispatchers.Main) {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        val params: Map<String, String> = try {
            server.use { s ->
                var got: Map<String, String>? = null
                while (got == null) {
                    s.accept().use { sock ->
                        val line = sock.getInputStream().bufferedReader().readLine().orEmpty() // GET /auth/callback?... HTTP/1.1
                        val path = line.split(' ').getOrNull(1).orEmpty()
                        val ok = path.startsWith("/auth/callback")
                        val html = if (ok) "<html><body style='background:#000;color:#fff;font-family:sans-serif;text-align:center;padding-top:30vh'>" +
                            "<h2>ERHAN AI</h2><p>Giriş tamamlandı. Uygulamaya geri dönebilirsin.</p></body></html>" else "Not found"
                        val body = html.toByteArray()
                        sock.getOutputStream().apply {
                            write(("HTTP/1.1 ${if (ok) "200 OK" else "404 Not Found"}\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n").toByteArray())
                            write(body); flush()
                        }
                        if (ok) got = parseQuery(path)
                    }
                }
                got!!
            }
        } catch (e: Exception) { return@withContext fail("Giriş zaman aşımına uğradı veya iptal edildi.") }

        params["error"]?.let { return@withContext fail("OpenAI girişi reddetti: ${params["error_description"] ?: it}") }
        if (params["state"] != state) return@withContext fail("Güvenlik kontrolü başarısız (state uyuşmadı).")
        val code = params["code"] ?: return@withContext fail("Yetkilendirme kodu gelmedi.")
        val clientId = params["client_id"]?.takeIf { it.isNotBlank() } ?: saved ?: return@withContext fail("OpenAI istemci kimliği vermedi.")
        secure.put("siwc_client_id", clientId)

        val form = FormBody.Builder().add("grant_type", "authorization_code").add("client_id", clientId).add("code", code)
            .add("code_verifier", verifier).add("redirect_uri", REDIRECT).add("resource", RESOURCE).build()
        val tok = http.newCall(Request.Builder().url(TOKEN).post(form).build()).execute().use { r ->
            val t = r.body?.string().orEmpty()
            if (!r.isSuccessful) return@withContext fail("Token alınamadı (${r.code}): ${t.take(200)}")
            JSONObject(t)
        }
        val claims = try { verifyIdToken(tok.optString("id_token"), clientId, nonce) } catch (e: Exception) { return@withContext fail("Kimlik doğrulanamadı: ${e.message}") }
        val scope = tok.optString("scope")
        val record = JSONObject()
            .put("access", tok.getString("access_token")).put("refresh", tok.optString("refresh_token"))
            .put("exp", System.currentTimeMillis() / 1000 + tok.optLong("expires_in", 3600)).put("scope", scope)
            .put("sub", claims.optString("sub")).put("email", claims.optString("email")).put("name", claims.optString("name"))
        secure.put("siwc_tokens", record.toString())
        logger.log("chatgpt", "Giriş yapıldı (${claims.optString("email")}), plan kullanımı: ${scope.contains("chatgpt.tokens.use.direct")}")
        val st = load().copy(message = if (scope.contains("chatgpt.tokens.use.direct")) "ChatGPT hesabı bağlandı." else "Giriş yapıldı ama ChatGPT plan kullanımı izni verilmedi (Plus/Pro gerekir).")
        _status.value = st
        st
    }

    private fun fail(msg: String): Status { logger.log("chatgpt", msg); return _status.value.copy(message = msg) }

    fun signOut() {
        secure.delete("siwc_tokens")
        _status.value = Status(false, message = "ChatGPT hesabının bağlantısı kesildi.")
    }

    /** ID token: imza (JWKS, RS256), issuer, audience, son kullanma ve nonce kontrolu. */
    private fun verifyIdToken(jwt: String, clientId: String, nonce: String): JSONObject {
        val parts = jwt.split('.')
        require(parts.size == 3) { "ID token yok" }
        val header = JSONObject(String(unb64(parts[0])))
        val payload = JSONObject(String(unb64(parts[1])))
        require(header.optString("alg") == "RS256") { "beklenmeyen algoritma" }
        val keys = http.newCall(Request.Builder().url(JWKS).build()).execute().use { JSONObject(it.body?.string() ?: "{}").optJSONArray("keys") ?: JSONArray() }
        val jwk = (0 until keys.length()).map { keys.getJSONObject(it) }.firstOrNull { it.optString("kid") == header.optString("kid") } ?: error("anahtar bulunamadı")
        fun big(s: String) = BigInteger(1, unb64(s))
        val pub = KeyFactory.getInstance("RSA").generatePublic(RSAPublicKeySpec(big(jwk.getString("n")), big(jwk.getString("e"))))
        val sig = Signature.getInstance("SHA256withRSA").apply { initVerify(pub); update("${parts[0]}.${parts[1]}".toByteArray()) }
        require(sig.verify(unb64(parts[2]))) { "imza geçersiz" }
        require(payload.optString("iss").trimEnd('/') == ISSUER) { "issuer" }
        val aud = payload.opt("aud")
        require(aud == clientId || (aud is JSONArray && (0 until aud.length()).any { aud.optString(it) == clientId })) { "audience" }
        require(payload.optLong("exp") > System.currentTimeMillis() / 1000) { "süresi dolmuş" }
        require(payload.optString("nonce") == nonce) { "nonce" }
        return payload
    }

    /** Gecerli erisim belirteci; gerekirse yeniler (yenileme belirteci her seferinde degisir). */
    private fun accessToken(): String {
        val rec = JSONObject(secure.get("siwc_tokens") ?: throw Exception("ChatGPT hesabı bağlı değil."))
        if (rec.optLong("exp") - 60 > System.currentTimeMillis() / 1000) return rec.getString("access")
        val clientId = secure.get("siwc_client_id") ?: throw Exception("İstemci kimliği yok, yeniden giriş yap.")
        val form = FormBody.Builder().add("grant_type", "refresh_token").add("client_id", clientId)
            .add("refresh_token", rec.optString("refresh")).add("resource", RESOURCE).build()
        val t = http.newCall(Request.Builder().url(TOKEN).post(form).build()).execute().use { r ->
            val b = r.body?.string().orEmpty()
            if (!r.isSuccessful) { signOut(); throw Exception("ChatGPT oturumu yenilenemedi; yeniden giriş yap.") }
            JSONObject(b)
        }
        rec.put("access", t.getString("access_token")).put("refresh", t.optString("refresh_token", rec.optString("refresh")))
            .put("exp", System.currentTimeMillis() / 1000 + t.optLong("expires_in", 3600))
        t.optString("scope").takeIf { it.isNotBlank() }?.let { rec.put("scope", it) }
        secure.put("siwc_tokens", rec.toString())
        return rec.getString("access")
    }

    private fun model(token: String): String {
        secure.get("siwc_model")?.let { return it }
        val data = http.newCall(Request.Builder().url("https://api.openai.com/v1/models").header("Authorization", "Bearer $token").build()).execute().use { r ->
            val b = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw Exception("Model listesi alınamadı (${r.code}).")
            JSONObject(b).optJSONArray("data") ?: JSONArray()
        }
        val list = (0 until data.length()).map { data.getJSONObject(it) }.filter { it.optString("visibility", "list") == "list" }
            .map { it.optString("slug").ifBlank { it.optString("id") } }.filter { it.isNotBlank() }
        val pick = list.firstOrNull() ?: throw Exception("Bu hesapta kullanılabilir model yok.")
        secure.put("siwc_model", pick)
        return pick
    }

    suspend fun respond(system: String, turns: List<Pair<Boolean, String>>): String = withContext(Dispatchers.IO) {
        val token = accessToken()
        val input = JSONArray()
        turns.forEach { (user, text) -> input.put(JSONObject().put("role", if (user) "user" else "assistant").put("content", text)) }
        val body = JSONObject().put("model", model(token)).put("instructions", system).put("input", input).put("store", false).put("stream", true)
        val req = Request.Builder().url("https://api.openai.com/v1/responses").header("Authorization", "Bearer $token")
            .post(body.toString().toRequestBody("application/json".toMediaType())).build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) {
                val b = r.body?.string().orEmpty()
                if (r.code == 404 || r.code == 400) secure.delete("siwc_model")
                throw Exception("ChatGPT isteği başarısız (${r.code}): ${runCatching { JSONObject(b).getJSONObject("error").optString("message") }.getOrDefault(b.take(160))}")
            }
            collectSse(r.body!!.charStream().buffered().lineSequence())
        }
    }
}
