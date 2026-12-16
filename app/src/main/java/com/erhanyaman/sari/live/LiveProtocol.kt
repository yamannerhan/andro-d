package com.erhanyaman.sari.live

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64

/** Gemini Live API (BidiGenerateContent) mesajlari: kurulum olusturma ve sunucu mesajlarini cozme. Saf Kotlin, birim testli. */
object LiveProtocol {
    const val ENDPOINT = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

    sealed class Event {
        object SetupComplete : Event()
        class Audio(val pcm: ByteArray) : Event()
        data class InputText(val text: String) : Event()
        data class OutputText(val text: String) : Event()
        object Interrupted : Event()
        object TurnComplete : Event()
        object GenerationComplete : Event()
        data class ToolCall(val calls: List<Call>) : Event()
        data class ToolCancel(val ids: List<String>) : Event()
        data class GoAway(val timeLeft: String) : Event()
        data class Resumption(val handle: String, val resumable: Boolean) : Event()
        data class Error(val message: String) : Event()
    }

    data class Call(val id: String, val name: String, val args: JSONObject)

    fun setup(
        model: String,
        voice: String,
        system: String,
        functionDeclarations: JSONArray?,
        resumeHandle: String?,
        googleSearch: Boolean,
        vad: Boolean = false,
    ): JSONObject {
        val tools = JSONArray()
        if (functionDeclarations != null && functionDeclarations.length() > 0) tools.put(JSONObject().put("functionDeclarations", functionDeclarations))
        if (googleSearch) tools.put(JSONObject().put("googleSearch", JSONObject()))
        val setup = JSONObject()
            .put("model", if (model.startsWith("models/")) model else "models/$model")
            .put("generationConfig", JSONObject()
                .put("responseModalities", JSONArray().put("AUDIO"))
                .put("speechConfig", JSONObject().put("voiceConfig", JSONObject()
                    .put("prebuiltVoiceConfig", JSONObject().put("voiceName", voice)))))
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .apply { if (tools.length() > 0) put("tools", tools) }
            .put("inputAudioTranscription", JSONObject())
            .put("outputAudioTranscription", JSONObject())
            .put("contextWindowCompression", JSONObject().put("slidingWindow", JSONObject()))
            .put("sessionResumption", if (resumeHandle != null) JSONObject().put("handle", resumeHandle) else JSONObject())
        if (vad) {
            // Hizli konusma algilama: konusma baslangicini hassas yakala, kisa sessizlikte cevaba gec
            setup.put("realtimeInputConfig", JSONObject().put("automaticActivityDetection", JSONObject()
                .put("startOfSpeechSensitivity", "START_SENSITIVITY_HIGH")
                .put("endOfSpeechSensitivity", "END_SENSITIVITY_HIGH")
                .put("prefixPaddingMs", 120)
                .put("silenceDurationMs", 400)))
            // Dusunme payi kapali: cevap konusma biter bitmez baslar
            setup.getJSONObject("generationConfig").put("thinkingConfig", JSONObject().put("thinkingBudget", 0))
        }
        return JSONObject().put("setup", setup)
    }

    fun audio(pcm: ByteArray, len: Int): String = JSONObject().put("realtimeInput", JSONObject().put("audio", JSONObject()
        .put("data", Base64.getEncoder().encodeToString(pcm.copyOf(len)))
        .put("mimeType", "audio/pcm;rate=16000"))).toString()

    fun audioStreamEnd(): String = JSONObject().put("realtimeInput", JSONObject().put("audioStreamEnd", true)).toString()

    fun text(text: String): String = JSONObject().put("clientContent", JSONObject()
        .put("turns", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", text)))))
        .put("turnComplete", true)).toString()

    fun image(jpeg: ByteArray): String = JSONObject().put("realtimeInput", JSONObject().put("video", JSONObject()
        .put("data", Base64.getEncoder().encodeToString(jpeg))
        .put("mimeType", "image/jpeg"))).toString()

    /** Konusmayi kesmeden calisan araclar: ses rengi ve ses efektleri. */
    val SILENT_TOOLS = setOf("ses_degistir", "efekt", "deli_ses", "ozel_ses")

    fun markAsync(decl: JSONArray): JSONArray {
        for (i in 0 until decl.length()) decl.optJSONObject(i)?.let { if (it.optString("name") in SILENT_TOOLS) it.put("behavior", "NON_BLOCKING") }
        return decl
    }

    fun toolResponse(items: List<Triple<String, String, JSONObject>>, async: Boolean = false): String {
        val arr = JSONArray()
        items.forEach { (id, name, resp) ->
            if (async && name in SILENT_TOOLS) resp.put("scheduling", "SILENT")
            arr.put(JSONObject().put("id", id).put("name", name).put("response", resp))
        }
        return JSONObject().put("toolResponse", JSONObject().put("functionResponses", arr)).toString()
    }

    fun parse(text: String): List<Event> {
        val o = try { JSONObject(text) } catch (e: Exception) { return listOf(Event.Error("Çözülemeyen sunucu mesajı")) }
        val out = ArrayList<Event>()
        if (o.has("setupComplete")) out += Event.SetupComplete
        o.optJSONObject("serverContent")?.let { sc ->
            sc.optJSONObject("inputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { out += Event.InputText(it) }
            sc.optJSONObject("modelTurn")?.optJSONArray("parts")?.let { parts ->
                for (i in 0 until parts.length()) {
                    val p = parts.getJSONObject(i)
                    p.optJSONObject("inlineData")?.let { d ->
                        if (d.optString("mimeType").startsWith("audio/")) {
                            runCatching { Base64.getDecoder().decode(d.getString("data")) }.getOrNull()?.let { out += Event.Audio(it) }
                        }
                    }
                }
            }
            sc.optJSONObject("outputTranscription")?.optString("text")?.takeIf { it.isNotEmpty() }?.let { out += Event.OutputText(it) }
            if (sc.optBoolean("interrupted")) out += Event.Interrupted
            if (sc.optBoolean("generationComplete")) out += Event.GenerationComplete
            if (sc.optBoolean("turnComplete")) out += Event.TurnComplete
        }
        o.optJSONObject("toolCall")?.optJSONArray("functionCalls")?.let { fc ->
            val calls = (0 until fc.length()).map { i ->
                val c = fc.getJSONObject(i)
                Call(c.optString("id"), c.optString("name"), c.optJSONObject("args") ?: JSONObject())
            }
            if (calls.isNotEmpty()) out += Event.ToolCall(calls)
        }
        o.optJSONObject("toolCallCancellation")?.optJSONArray("ids")?.let { ids ->
            out += Event.ToolCancel((0 until ids.length()).map { ids.optString(it) })
        }
        o.optJSONObject("goAway")?.let { out += Event.GoAway(it.optString("timeLeft")) }
        o.optJSONObject("sessionResumptionUpdate")?.let { r ->
            val h = r.optString("newHandle")
            if (h.isNotBlank()) out += Event.Resumption(h, r.optBoolean("resumable", true))
        }
        return out
    }

    /** WebSocket kapanis kodu/nedenini kullaniciya anlasilir Turkce metne cevirir. */
    fun closeReason(code: Int, reason: String): String {
        val r = reason.lowercase()
        return when {
            "api key" in r || "api_key" in r || "permission" in r || "unauthenticated" in r -> "API anahtarı geçersiz veya yetkisiz."
            "quota" in r || "exceeded" in r || "resource_exhausted" in r || "billing" in r -> "Bağlantı yoğun, yedek ses modeliyle yeniden bağlanılıyor…"
            "not found" in r || "not supported" in r || "is not found" in r -> "Seçili canlı ses modeli bu anahtarla kullanılamıyor."
            code == 1007 -> "Kurulum isteği reddedildi: $reason"
            code == 1011 -> "Sunucuda geçici hata."
            else -> "Bağlantı kapandı ($code) ${reason.take(120)}"
        }
    }

    fun isModelProblem(reason: String): Boolean {
        val r = reason.lowercase()
        return ("not found" in r || "not supported" in r || "unsupported" in r) && "model" in r && "search" !in r && "tool" !in r
    }

    fun isToolProblem(reason: String): Boolean {
        val r = reason.lowercase()
        return "search" in r || "tool" in r || "function" in r
    }

    fun isQuotaProblem(reason: String): Boolean {
        val r = reason.lowercase()
        return "quota" in r || "exceeded" in r || "resource_exhausted" in r || "rate limit" in r
    }

    fun isAuthProblem(reason: String): Boolean {
        val r = reason.lowercase()
        return "api key" in r || "api_key" in r || "unauthenticated" in r || "permission denied" in r
    }

    /** /v1beta/models yanitindan canli (bidi) modelleri tercih sirasina gore secer. */
    fun pickLiveModels(modelsJson: JSONObject): List<String> {
        val arr = modelsJson.optJSONArray("models") ?: return emptyList()
        val live = (0 until arr.length()).map { arr.getJSONObject(it) }
            .filter { (it.optJSONArray("supportedGenerationMethods")?.toString() ?: "").contains("bidiGenerateContent") }
            .map { it.optString("name").removePrefix("models/") }
        fun rank(m: String) = when {
            "native-audio" in m && "latest" in m -> 0
            "native-audio" in m && "preview" !in m -> 1
            "native-audio" in m -> 2
            "live" in m && "thinking" !in m -> 3
            else -> 4
        }
        return live.sortedWith(compareBy<String> { rank(it) }.thenByDescending { it })
    }
}
