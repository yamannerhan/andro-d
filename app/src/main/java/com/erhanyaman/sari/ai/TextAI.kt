package com.erhanyaman.sari.ai

import com.erhanyaman.sari.security.SecureStore
import com.erhanyaman.sari.util.Logger
import com.erhanyaman.sari.util.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject

/**
 * Yazili sohbet icin bagimsiz yapay zeka modulleri: Gemini, ChatGPT (OpenAI API), Claude (Anthropic API).
 * Hepsi kullanicinin KENDI API anahtariyla, resmi REST uclariyla calisir. Hesap girisi taklit edilmez.
 * Canli (sesli) konusma her zaman Gemini Live ile yapilir.
 */
class TextAI(private val http: OkHttpClient, private val secure: SecureStore, private val settings: Settings, private val gemini: GeminiClient, private val logger: Logger, val chatgpt: ChatGptAccount) {
    enum class Provider(val id: String, val title: String) { GEMINI("gemini", "Gemini"), OPENAI("openai", "ChatGPT"), CLAUDE("claude", "Claude") }

    data class Turn(val user: Boolean, val text: String)
    data class Answer(val text: String, val provider: Provider, val sources: List<GeminiClient.Source> = emptyList())

    private val json = "application/json; charset=utf-8".toMediaType()

    fun key(p: Provider): String? = when (p) {
        Provider.GEMINI -> gemini.apiKey
        Provider.OPENAI -> secure.get("openai_api_key")?.takeIf { it.isNotBlank() }
        Provider.CLAUDE -> secure.get("anthropic_api_key")?.takeIf { it.isNotBlank() }
    }

    fun setKey(p: Provider, k: String?) {
        when (p) {
            Provider.GEMINI -> gemini.apiKey = k
            Provider.OPENAI -> if (k.isNullOrBlank()) secure.delete("openai_api_key") else secure.put("openai_api_key", k.trim())
            Provider.CLAUDE -> if (k.isNullOrBlank()) secure.delete("anthropic_api_key") else secure.put("anthropic_api_key", k.trim())
        }
    }

    fun connected(p: Provider) = key(p) != null || (p == Provider.OPENAI && chatgpt.status.value.planUsage)

    /** Hata veren saglayici bir sure dinlenir (kota bitti, anahtar gecersiz, sunucu hatasi) ve otomatik yedege gecilir. */
    private val cooldown = java.util.concurrent.ConcurrentHashMap<Provider, Long>()
    fun healthy(p: Provider) = (cooldown[p] ?: 0L) < System.currentTimeMillis()
    private fun rest(p: Provider, e: Throwable) {
        val m = (e.message ?: "").lowercase()
        val minutes = when {
            m.contains("bakiye") || m.contains("kota") || m.contains("geçersiz") || m.contains("yetkisiz") -> 60L
            else -> 3L
        }
        cooldown[p] = System.currentTimeMillis() + minutes * 60_000L
        logger.log("sohbet", "${p.title} hata verdi (${e.message}); $minutes dk yedek kullanılacak.")
    }

    /** Ayarlardaki secim; "auto" ise bagli olan ilk saglayici. Hata veren saglayici gecici olarak atlanir. */
    fun active(): Provider? {
        val sel = settings.textProvider
        Provider.values().firstOrNull { it.id == sel }?.let { if (connected(it) && healthy(it)) return it }
        return listOf(Provider.GEMINI, Provider.OPENAI, Provider.CLAUDE).firstOrNull { connected(it) && healthy(it) }
            ?: listOf(Provider.GEMINI, Provider.OPENAI, Provider.CLAUDE).firstOrNull { connected(it) }
    }

    suspend fun test(p: Provider, k: String): String = withContext(Dispatchers.IO) {
        when (p) {
            Provider.GEMINI -> gemini.test(k)
            Provider.OPENAI -> "Bağlandı. Model: " + pickOpenAi(k)
            Provider.CLAUDE -> "Bağlandı. Model: " + pickClaude(k)
        }
    }

    private fun get(url: String, headers: Map<String, String>): JSONObject {
        val b = Request.Builder().url(url)
        headers.forEach { (k, v) -> b.header(k, v) }
        http.newCall(b.build()).execute().use { r ->
            val t = r.body?.string().orEmpty()
            if (!r.isSuccessful) throw Exception(errorText(r.code, t))
            return JSONObject(t)
        }
    }

    private fun errorText(code: Int, body: String): String {
        val m = runCatching { JSONObject(body).getJSONObject("error").optString("message") }.getOrNull().orEmpty()
        return when (code) {
            401, 403 -> "API anahtarı geçersiz veya yetkisiz."
            429 -> if (m.contains("credit", true) || m.contains("quota", true) || m.contains("billing", true)) "Bu yapay zekâ hesabının bakiyesi/kotası bitti." else "Çok sık istek gönderildi, biraz bekleniyor."
            in 500..599 -> "Yapay zekâ sunucusu geçici olarak yanıt vermiyor."
            else -> "Yapay zekâ isteği başarısız oldu ($code)."
        }
    }

    /** Model adlari koda sabit yazilmaz: saglayicinin model listesinden secilir ve saklanir. */
    private fun pickOpenAi(k: String): String {
        settings.openAiModel.takeIf { it.isNotBlank() }?.let { return it }
        val data = get("https://api.openai.com/v1/models", mapOf("Authorization" to "Bearer $k")).optJSONArray("data") ?: JSONArray()
        val ids = (0 until data.length()).map { data.getJSONObject(it).optString("id") }
            .filter { it.startsWith("gpt-") && listOf("audio", "realtime", "image", "transcribe", "tts", "search", "instruct").none { b -> b in it } }
        val pick = ids.filter { "mini" in it }.maxOrNull() ?: ids.maxOrNull() ?: throw Exception("Kullanılabilir ChatGPT modeli bulunamadı.")
        settings.openAiModel = pick
        return pick
    }

    private fun pickClaude(k: String): String {
        settings.claudeModel.takeIf { it.isNotBlank() }?.let { return it }
        val data = get("https://api.anthropic.com/v1/models?limit=100", mapOf("x-api-key" to k, "anthropic-version" to "2023-06-01")).optJSONArray("data") ?: JSONArray()
        val ids = (0 until data.length()).map { data.getJSONObject(it).optString("id") } // en yeni once gelir
        val pick = ids.firstOrNull { "sonnet" in it } ?: ids.firstOrNull() ?: throw Exception("Kullanılabilir Claude modeli bulunamadı.")
        settings.claudeModel = pick
        return pick
    }

    /** Secilen saglayici hata verirse diger bagli saglayicilarla (once hizli olan) otomatik tekrar dener; kullanici hata gormez. */
    suspend fun chat(system: String, history: List<Turn>, provider: Provider? = active(), search: Boolean = false, onDelta: ((String) -> Unit)? = null): Answer {
        val first = provider ?: throw Exception("Bağlı yapay zekâ yok. Menü > Yapay Zeka Bağlantıları'ndan bir anahtar ekleyin.")
        val order = (listOf(first) + listOf(Provider.GEMINI, Provider.OPENAI, Provider.CLAUDE).filter { it != first && connected(it) && healthy(it) }).distinct()
        var last: Throwable? = null
        for (p in order) {
            try {
                return chatOnce(system, history, p, search && p == Provider.GEMINI, onDelta)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                last = e; rest(p, e)
            }
        }
        throw Exception(last?.message ?: "Yapay zekâ şu an cevap veremedi.")
    }

    private suspend fun chatOnce(system: String, history: List<Turn>, provider: Provider?, search: Boolean, onDelta: ((String) -> Unit)?): Answer = withContext(Dispatchers.IO) {
        val p = provider ?: throw Exception("Bağlı yapay zekâ yok. Ayarlar > Hesap ve Bağlantılar'dan bir API anahtarı ekleyin.")
        logger.log("sohbet", "${p.title} isteği")
        if (p == Provider.OPENAI && chatgpt.status.value.planUsage) {
            return@withContext Answer(chatgpt.respond(system, history.map { it.user to it.text }), p)
        }
        val k = key(p) ?: throw Exception("${p.title} bağlı değil.")
        when (p) {
            Provider.GEMINI -> {
                val turns = history.map { GeminiClient.Turn(if (it.user) "user" else "model", it.text) }
                val r = if (onDelta != null) gemini.stream(system, turns, search, onDelta) else gemini.generate(system, turns, useSearch = search)
                Answer(r.text, p, r.sources)
            }
            Provider.OPENAI -> {
                val msgs = JSONArray().put(JSONObject().put("role", "system").put("content", system))
                history.forEach { msgs.put(JSONObject().put("role", if (it.user) "user" else "assistant").put("content", it.text)) }
                val body = JSONObject().put("model", pickOpenAi(k)).put("messages", msgs)
                val req = Request.Builder().url("https://api.openai.com/v1/chat/completions").header("Authorization", "Bearer $k")
                    .post(body.toString().toRequestBody(json)).build()
                http.newCall(req).execute().use { r ->
                    val t = r.body?.string().orEmpty()
                    if (!r.isSuccessful) throw Exception(errorText(r.code, t))
                    Answer(JSONObject(t).getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content").trim(), p)
                }
            }
            Provider.CLAUDE -> {
                val msgs = JSONArray()
                history.dropWhile { !it.user }.forEach { msgs.put(JSONObject().put("role", if (it.user) "user" else "assistant").put("content", it.text)) }
                val body = JSONObject().put("model", pickClaude(k)).put("max_tokens", 2048).put("system", system).put("messages", msgs)
                val req = Request.Builder().url("https://api.anthropic.com/v1/messages").header("x-api-key", k).header("anthropic-version", "2023-06-01")
                    .post(body.toString().toRequestBody(json)).build()
                http.newCall(req).execute().use { r ->
                    val t = r.body?.string().orEmpty()
                    if (!r.isSuccessful) throw Exception(errorText(r.code, t))
                    val c = JSONObject(t).getJSONArray("content")
                    Answer((0 until c.length()).joinToString("") { c.getJSONObject(it).optString("text") }.trim(), p)
                }
            }
        }
    }
}
