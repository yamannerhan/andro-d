package com.erhanyaman.erhanadmin

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** GitHub Contents API ile lisans deposundaki JSON dosyalarini okur/yazar (push). */
class GitHub(private val token: () -> String?, private val repo: () -> String) {
    private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()
    class GhException(msg: String) : Exception(msg)

    data class File(val text: String, val sha: String?)

    private fun req(url: String) = Request.Builder().url(url)
        .header("Accept", "application/vnd.github+json").header("User-Agent", "ERHAN-AI-Admin")
        .header("X-GitHub-Api-Version", "2022-11-28")
        .apply { token()?.takeIf { it.isNotBlank() }?.let { header("Authorization", "Bearer $it") } }

    fun read(path: String, branch: String = "main"): File {
        http.newCall(req("https://api.github.com/repos/${repo()}/contents/$path?ref=$branch").build()).execute().use { r ->
            val body = r.body?.string().orEmpty()
            if (r.code == 404) return File("", null)
            if (!r.isSuccessful) throw GhException(err(r.code, body))
            val o = JSONObject(body)
            val text = String(java.util.Base64.getMimeDecoder().decode(o.getString("content")), Charsets.UTF_8)
            return File(text, o.getString("sha"))
        }
    }

    fun write(path: String, text: String, sha: String?, message: String, branch: String = "main") {
        val o = JSONObject().put("message", message).put("branch", branch)
            .put("content", java.util.Base64.getEncoder().encodeToString(text.toByteArray(Charsets.UTF_8)))
        if (sha != null) o.put("sha", sha)
        http.newCall(req("https://api.github.com/repos/${repo()}/contents/$path").put(o.toString().toRequestBody("application/json".toMediaType())).build()).execute().use { r ->
            if (!r.isSuccessful) throw GhException(err(r.code, r.body?.string().orEmpty()))
        }
    }

    fun writeBytes(path: String, bytes: ByteArray, sha: String?, message: String, branch: String = "main") {
        val o = JSONObject().put("message", message).put("branch", branch).put("content", java.util.Base64.getEncoder().encodeToString(bytes))
        if (sha != null) o.put("sha", sha)
        http.newCall(req("https://api.github.com/repos/${repo()}/contents/$path").put(o.toString().toRequestBody("application/json".toMediaType())).build()).execute().use { r ->
            if (!r.isSuccessful) throw GhException(err(r.code, r.body?.string().orEmpty()))
        }
    }

    /** Oku-degistir-yaz; arada baskasi degistirdiyse (409/422) bir kez yeniden dener. */
    fun update(path: String, message: String, change: (String) -> String) {
        repeat(2) { attempt ->
            val f = read(path)
            try { write(path, change(f.text), f.sha, message); return } catch (e: GhException) { if (attempt == 1 || !(e.message ?: "").contains("409")) throw e }
        }
    }

    fun check(): String {
        http.newCall(req("https://api.github.com/repos/${repo()}").build()).execute().use { r ->
            val b = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw GhException(err(r.code, b))
            val p = JSONObject(b).optJSONObject("permissions")
            return if (p?.optBoolean("push") == true) "Bağlantı tamam: ${repo()} (yazma izni var)" else "Depo okunuyor ama yazma izni yok. Jetona Contents: Read and write izni ver."
        }
    }

    private fun err(code: Int, body: String): String {
        val m = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
        return when (code) {
            401 -> "GitHub jetonu geçersiz (401)."
            403 -> "GitHub izin vermedi (403): $m"
            404 -> "Depo veya dosya bulunamadı (404)."
            409 -> "Çakışma (409): $m"
            else -> "GitHub hatası $code: $m"
        }
    }
}
