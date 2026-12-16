package com.erhanyaman.sari.ai

import android.util.Base64
import com.erhanyaman.sari.security.SecureStore
import com.erhanyaman.sari.util.Logger
import com.erhanyaman.sari.util.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.delay
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Google Gemini REST API (generativelanguage.googleapis.com/v1beta).
 * Model adi kodda sabit DEGIL: liste API'den cekilir, kullanici Ayarlar'dan secer.
 * API key yalnizca SecureStore'da (Android Keystore ile sifreli) tutulur.
 */
class GeminiClient(
    private val http: OkHttpClient,
    private val secure: SecureStore,
    private val settings: Settings,
    private val logger: Logger,
) {
    data class Turn(val role: String, val text: String) // role: user | model

    data class Source(val title: String, val url: String)

    data class Reply(val text: String, val sources: List<Source> = emptyList(), val searchQueries: List<String> = emptyList())

    class GeminiException(val kind: String, message: String) : Exception(message)

    private val base = "https://generativelanguage.googleapis.com/v1beta"
    private val json = "application/json; charset=utf-8".toMediaType()

    var apiKey: String?
        get() = secure.get("gemini_api_key")?.takeIf { it.isNotBlank() }
        set(v) { if (v.isNullOrBlank()) secure.delete("gemini_api_key") else secure.put("gemini_api_key", v.trim()) }

    val isConfigured: Boolean get() = apiKey != null

    /** generateContent destekleyen modelleri API'den listeler. */
    suspend fun listModels(keyOverride: String? = null): List<String> = withContext(Dispatchers.IO) {
        val key = keyOverride ?: apiKey ?: throw GeminiException("anahtar", "Yapay zekâ anahtarı girilmemiş.")
        val out = ArrayList<String>()
        var token: String? = null
        do {
            val url = "$base/models?pageSize=100" + (token?.let { "&pageToken=$it" } ?: "")
            val req = Request.Builder().url(url).header("x-goog-api-key", key).get().build()
            http.newCall(req).execute().use { r ->
                val body = r.body?.string() ?: ""
                if (!r.isSuccessful) throw error(r.code, body)
                val o = JSONObject(body)
                val arr = o.optJSONArray("models") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val m = arr.getJSONObject(i)
                    val methods = m.optJSONArray("supportedGenerationMethods")?.toString() ?: ""
                    if ("generateContent" in methods) out += m.optString("name").removePrefix("models/")
                }
                token = o.optString("nextPageToken").takeIf { it.isNotBlank() }
            }
        } while (token != null)
        out
    }

    /** Listeden makul bir varsayilan secer (sohbet icin hizli "flash" ailesi); kullanici degistirebilir. */
    /** Kullanimdan kalkan / erisilemeyen modeller (bir daha secilmez). */
    private fun dead(): Set<String> = settings.raw.getStringSet("dead_models", emptySet())!!.toSet()
    private fun markDead(m: String) { settings.raw.edit().putStringSet("dead_models", dead() + m).apply() }

    /**
     * Sabit, ucretsiz katmani en genis model: Google'in her zaman guncel "flash-lite" takma adi. Model surekli degismez;
     * yalnizca erisilemezse bir sonrakine gecilir.
     */
    fun pickDefault(models: List<String>, deadSet: Set<String> = emptySet()): String? {
        val bad = listOf("image", "tts", "audio", "live", "embedding", "aqa", "vision", "learnlm", "robotics", "computer-use", "thinking")
        val chat = models.filter { m -> bad.none { m.contains(it) } && m.startsWith("gemini") && m !in deadSet }
        listOf("gemini-flash-lite-latest", "gemini-flash-latest").firstOrNull { it in chat }?.let { return it }
        fun v(m: String) = Regex("gemini-(\\d+(?:\\.\\d+)?)").find(m)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
        val st = chat.filter { !it.contains("exp") && !it.contains("preview") }.ifEmpty { chat }
        st.filter { it.contains("flash-lite") }.maxByOrNull { v(it) }?.let { return it }
        return st.filter { it.contains("flash") }.maxByOrNull { v(it) } ?: st.maxByOrNull { v(it) }
    }

    suspend fun ensureModel(): String {
        settings.model.takeIf { it.isNotBlank() && it !in dead() }?.let { return it }
        val picked = pickDefault(listModels(), dead()) ?: throw GeminiException("model", "Kullanılabilir yapay zekâ modeli bulunamadı.")
        settings.model = picked
        return picked
    }

    /** Baglanti testi: gercek bir istek atar. */
    suspend fun test(key: String): String {
        val models = listModels(key)
        if (models.isEmpty()) throw GeminiException("model", "Anahtar geçerli ama model listesi boş.")
        return "Bağlantı başarılı. ${models.size} model erişilebilir."
    }

    suspend fun generate(
        system: String,
        history: List<Turn>,
        useSearch: Boolean = false,
        imagePng: ByteArray? = null,
        temperature: Double = 0.6,
        inlineMime: String = "image/png",
    ): Reply = withContext(Dispatchers.IO) {
        val key = apiKey ?: throw GeminiException("anahtar", "Yapay zekâ anahtarı girilmemiş. Ayarlar > Yapay Zekâ Bağlantıları'ndan ekleyin.")
        var model = ensureModel().let { m -> if (System.currentTimeMillis() - (quotaHit[m] ?: 0L) < 10 * 60_000L) nextModel(m) ?: m else m }
        val contents = JSONArray()
        history.forEachIndexed { i, t ->
            val parts = JSONArray().put(JSONObject().put("text", t.text))
            if (imagePng != null && i == history.lastIndex) {
                parts.put(JSONObject().put("inline_data", JSONObject()
                    .put("mime_type", inlineMime)
                    .put("data", Base64.encodeToString(imagePng, Base64.NO_WRAP))))
            }
            contents.put(JSONObject().put("role", t.role).put("parts", parts))
        }
        val body = JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", temperature).put("maxOutputTokens", 16384).apply {
                // Hizli cevap: flash modellerde "dusunme" kapali (2.5 flash destekler); uzun yazilar kesilmesin diye yuksek cikti siniri
                if (model.contains("flash") && model.contains("2.5")) put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
            })
        if (useSearch) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))

        // Gecici hatalarda (sunucu, kota, baglanti, bos yanit) otomatik tekrar; model yoksa yeniden secilir
        var last: GeminiException? = null
        for (attempt in 0 until 4) {
            val req = Request.Builder()
                .url("$base/models/$model:generateContent")
                .header("x-goog-api-key", key)
                .post(body.toString().toRequestBody(json))
                .build()
            val started = System.currentTimeMillis()
            try {
                http.newCall(req).execute().use { r ->
                    val txt = r.body?.string() ?: ""
                    if (!r.isSuccessful) throw error(r.code, txt)
                    val reply = parseReply(txt)
                    logger.log("gemini", "OK $model ${System.currentTimeMillis() - started} ms, arama=$useSearch, kaynak=${reply.sources.size}")
                    return@withContext reply
                }
            } catch (e: GeminiException) {
                logger.log("gemini", "HATA [${e.kind}] ${e.message} (deneme ${attempt + 1})")
                last = e
                when (e.kind) {
                    "anahtar" -> throw e
                    "model" -> { markDead(model); settings.model = ""; model = runCatching { ensureModel() }.getOrElse { throw e } }
                    // Kota dolunca ayri kotasi olan yedek modele gecilir (kullaniciya kota yazisi gosterilmez)
                    "kota" -> { quotaHit[model] = System.currentTimeMillis(); nextModel(model)?.let { model = it; logger.log("gemini", "Kota: $it modeline geçildi") } }
                    "bos" -> if (e.message?.contains("güvenlik") == true) throw e
                    // Arama araci bu modelde desteklenmiyorsa aramasiz dene; yine olmazsa baska modele gec
                    "bilinmeyen", "sunucu" -> if (body.has("tools")) body.remove("tools") else nextModel(model)?.let { model = it } ?: if (e.kind == "bilinmeyen") throw e else Unit
                }
            } catch (e: java.io.IOException) {
                logger.log("gemini", "BAĞLANTI ${e.message} (deneme ${attempt + 1})")
                last = GeminiException("baglanti", "İnternet bağlantısı kurulamadı: ${e.message ?: "bilinmeyen"}")
            }
            delay(if (last?.kind == "kota") listOf(2500L, 5000L, 8000L, 0L)[attempt] else listOf(700L, 1500L, 3000L, 0L)[attempt])
        }
        throw last?.let { if (it.message.orEmpty().any { c -> c in "abcdefghijklmnopqrstuvwxyz" } && it.message.orEmpty().contains(" the ", true)) GeminiException(it.kind, "Yapay zekâ şu an cevap veremedi, birazdan tekrar dene.") else it }
            ?: GeminiException("bilinmeyen", "Yapay zekâ şu an cevap veremedi, tekrar dene.")
    }

    /** Gorsel uretimi: API'deki "image" ciktili Gemini modeliyle (ucretsiz katmanda kapali olabilir). */
    suspend fun generateImage(prompt: String): Pair<ByteArray?, String> = withContext(Dispatchers.IO) {
        val key = apiKey ?: throw GeminiException("anahtar", "Yapay zekâ anahtarı girilmemiş.")
        val model = listModels().filter { "image" in it && "imagen" !in it }.sortedWith(compareBy<String> { "preview" in it }.thenByDescending { it }).firstOrNull()
            ?: throw GeminiException("model", "Bu anahtarla görsel üretebilen bir Gemini modeli bulunamadı.")
        val body = JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", JSONObject().put("responseModalities", JSONArray().put("TEXT").put("IMAGE")))
        val req = Request.Builder().url("$base/models/$model:generateContent").header("x-goog-api-key", key)
            .post(body.toString().toRequestBody(json)).build()
        http.newCall(req).execute().use { r ->
            val txt = r.body?.string() ?: ""
            if (!r.isSuccessful) throw error(r.code, txt)
            val parts = JSONObject(txt).optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
            var img: ByteArray? = null
            val sb = StringBuilder()
            for (i in 0 until parts.length()) {
                val p = parts.getJSONObject(i)
                (p.optJSONObject("inlineData") ?: p.optJSONObject("inline_data"))?.let { d -> img = Base64.decode(d.optString("data"), Base64.DEFAULT) }
                sb.append(p.optString("text"))
            }
            logger.log("gemini", "Görsel: $model ${if (img != null) "üretildi" else "üretilmedi"}")
            img to sb.toString().trim()
        }
    }

    private fun error(code: Int, body: String): GeminiException {
        val msg = runCatching { JSONObject(body).getJSONObject("error").optString("message") }.getOrNull().orEmpty()
        return when {
            code == 400 && msg.contains("API key", true) -> GeminiException("anahtar", "API anahtarı geçersiz.")
            code == 401 || code == 403 -> GeminiException("anahtar", "Yetkilendirme hatası (anahtar veya izin): $msg")
            code == 404 || msg.contains("no longer available", true) -> GeminiException("model", "Yapay zekâ modeli yenileniyor, lütfen tekrar dene.")
            code == 429 -> GeminiException("kota", "Şu an cevap veremedim, birazdan tekrar dener misin?")
            code >= 500 -> GeminiException("sunucu", "Yapay zekâ sunucusu geçici hata verdi ($code).")
            else -> GeminiException("bilinmeyen", "Yapay zekâ isteği tamamlanamadı ($code).").also { logger.log("gemini", "Ham hata $code: ${msg.take(300)}") }
        }
    }

    /** Konusma dokumunu (Turkce) yazim kurallarina gore duzeltir; anlam degistirmez. Hata olursa null. */
    suspend fun fixTranscript(t: String): String? = withContext(Dispatchers.IO) {
        if (t.length < 4 || apiKey == null) return@withContext null
        runCatching {
            val key = apiKey!!
            val model = ensureModel()
            val body = JSONObject()
                .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text",
                    "Sana sesli konuşmanın otomatik yazıya dökümü verilecek. Türkçe yazım, noktalama ve büyük-küçük harf hatalarını düzelt; yanlış duyulmuş kelimeleri bağlama göre en olası doğru Türkçe kelimeyle değiştir. Anlamı, kelime sırasını ve üslubu DEĞİŞTİRME, ekleme yapma. Uygulamanın adı EROAİ diye yazılır. Yalnızca düzeltilmiş metni yaz."))))
                .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", t)))))
                .put("generationConfig", JSONObject().put("temperature", 0.0).put("maxOutputTokens", 400).apply {
                    if (model.contains("2.5") && model.contains("flash")) put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
                })
            val req = Request.Builder().url("$base/models/$model:generateContent").header("x-goog-api-key", key).post(body.toString().toRequestBody(json)).build()
            http.newCall(req).execute().use { r -> if (!r.isSuccessful) null else parseReply(r.body?.string() ?: "").text.trim().takeIf { it.isNotBlank() && it.length < t.length * 2 + 20 } }
        }.getOrNull()
    }

    /**
     * Akan cevap (SSE): metin parca parca gelir, [onDelta] her parcada o ana kadarki metinle cagrilir.
     * Hata olursa normal generate'e (otomatik tekrarli) duser.
     */
    suspend fun stream(system: String, history: List<Turn>, useSearch: Boolean = false, onDelta: (String) -> Unit): Reply = withContext(Dispatchers.IO) {
        val key = apiKey ?: throw GeminiException("anahtar", "Yapay zekâ anahtarı girilmemiş. Ayarlar > Yapay Zekâ Bağlantıları'ndan ekleyin.")
        val model = ensureModel().let { m -> if (System.currentTimeMillis() - (quotaHit[m] ?: 0L) < 10 * 60_000L) nextModel(m) ?: m else m }
        val contents = JSONArray()
        history.forEach { t -> contents.put(JSONObject().put("role", t.role).put("parts", JSONArray().put(JSONObject().put("text", t.text)))) }
        val body = JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)
            .put("generationConfig", JSONObject().put("temperature", 0.6).put("maxOutputTokens", 16384).apply {
                if (model.contains("flash") && model.contains("2.5")) put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
            })
        if (useSearch) body.put("tools", JSONArray().put(JSONObject().put("google_search", JSONObject())))
        val started = System.currentTimeMillis()
        try {
            val req = Request.Builder().url("$base/models/$model:streamGenerateContent?alt=sse").header("x-goog-api-key", key)
                .post(body.toString().toRequestBody(json)).build()
            http.newCall(req).execute().use { r ->
                if (!r.isSuccessful) throw error(r.code, r.body?.string() ?: "")
                val src = r.body!!.source()
                val sb = StringBuilder()
                val sources = ArrayList<Source>()
                while (true) {
                    val line = src.readUtf8Line() ?: break
                    if (!line.startsWith("data:")) continue
                    val chunk = runCatching { parseReply(line.removePrefix("data:").trim()) }.getOrNull() ?: continue
                    if (chunk.text.isNotEmpty()) { sb.append(chunk.text); onDelta(sb.toString()) }
                    chunk.sources.forEach { s2 -> if (sources.none { it.url == s2.url }) sources += s2 }
                }
                if (sb.isEmpty()) throw GeminiException("bos", "Cevap boş geldi.")
                logger.log("gemini", "AKIŞ $model ${System.currentTimeMillis() - started} ms")
                Reply(sb.toString(), sources, emptyList())
            }
        } catch (e: GeminiException) {
            if (e.kind == "anahtar") throw e
            logger.log("gemini", "Akış hatası [${e.kind}], normal isteğe geçiliyor")
            generate(system, history, useSearch).also { onDelta(it.text) }
        } catch (e: java.io.IOException) {
            logger.log("gemini", "Akış bağlantı hatası, normal isteğe geçiliyor")
            generate(system, history, useSearch).also { onDelta(it.text) }
        }
    }

    /** Kotasi dolan modeller (10 dk dinlenir). */
    private val quotaHit = java.util.concurrent.ConcurrentHashMap<String, Long>()

    /** Ayni anahtarla ayri ucretsiz kotasi olan yedek metin modelleri. */
    private fun nextModel(cur: String): String? {
        val now = System.currentTimeMillis()
        return FALLBACK_MODELS.firstOrNull { it != cur && it !in dead() && now - (quotaHit[it] ?: 0L) > 10 * 60_000L }
    }

    companion object {
        val FALLBACK_MODELS = listOf("gemini-flash-lite-latest", "gemini-flash-latest", "gemini-3.5-flash-lite", "gemini-3.5-flash")

        fun parseReply(txt: String): Reply {
            val o = JSONObject(txt)
            val cands = o.optJSONArray("candidates")
            if (cands == null || cands.length() == 0) {
                val block = o.optJSONObject("promptFeedback")?.optString("blockReason").orEmpty()
                throw GeminiException("bos", if (block.isNotBlank()) "İstek güvenlik filtresine takıldı ($block)." else "Cevap boş geldi.")
            }
            val c = cands.getJSONObject(0)
            val parts = c.optJSONObject("content")?.optJSONArray("parts") ?: JSONArray()
            val sb = StringBuilder()
            for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
            val sources = ArrayList<Source>()
            val queries = ArrayList<String>()
            c.optJSONObject("groundingMetadata")?.let { gm ->
                gm.optJSONArray("groundingChunks")?.let { ch ->
                    for (i in 0 until ch.length()) {
                        val web = ch.getJSONObject(i).optJSONObject("web") ?: continue
                        val uri = web.optString("uri")
                        if (uri.isNotBlank() && sources.none { it.url == uri }) sources += Source(web.optString("title", uri), uri)
                    }
                }
                gm.optJSONArray("webSearchQueries")?.let { q -> for (i in 0 until q.length()) queries += q.optString(i) }
            }
            val text = sb.toString().trim()
            if (text.isEmpty()) throw GeminiException("bos", "Cevap boş geldi (${c.optString("finishReason")}).")
            return Reply(text, sources, queries)
        }
    }
}
