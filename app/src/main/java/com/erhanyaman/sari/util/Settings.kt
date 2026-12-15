package com.erhanyaman.sari.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Gizli olmayan ayarlar (tema, model adi, ses tercihleri). Gizli bilgiler SecureStore'da. */
class Settings(context: Context) {
    private val p = context.getSharedPreferences("sari_settings", Context.MODE_PRIVATE)
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes

    private fun bump() { _changes.value = _changes.value + 1 }

    var model: String
        get() = p.getString("model", "") ?: ""
        set(v) { p.edit().putString("model", v).apply(); bump() }
    var theme: String // "system" | "dark" | "light"
        get() = p.getString("theme", "dark") ?: "dark"
        set(v) { p.edit().putString("theme", v).apply(); bump() }
    var speakReplies: Boolean
        get() = p.getBoolean("speak", true)
        set(v) { p.edit().putBoolean("speak", v).apply(); bump() }
    var conversationMode: Boolean
        get() = p.getBoolean("conversation", false)
        set(v) { p.edit().putBoolean("conversation", v).apply(); bump() }
    var speechRate: Float
        get() = p.getFloat("rate", 1.0f)
        set(v) { p.edit().putFloat("rate", v).apply(); bump() }
    var speechPitch: Float
        get() = p.getFloat("pitch", 1.0f)
        set(v) { p.edit().putFloat("pitch", v).apply(); bump() }
    var blockSensitiveMemory: Boolean
        get() = p.getBoolean("block_sensitive", true)
        set(v) { p.edit().putBoolean("block_sensitive", v).apply(); bump() }
    var screenToGeminiAllowed: Boolean
        get() = p.getBoolean("screen_gemini", false)
        set(v) { p.edit().putBoolean("screen_gemini", v).apply(); bump() }
    var autoUpdateCheck: Boolean
        get() = p.getBoolean("auto_update", true)
        set(v) { p.edit().putBoolean("auto_update", v).apply(); bump() }
    var city: String
        get() = p.getString("city", "") ?: ""
        set(v) { p.edit().putString("city", v).apply(); bump() }
    var lastCommand: String
        get() = p.getString("last_cmd", "") ?: ""
        set(v) { p.edit().putString("last_cmd", v).apply(); bump() }
    var onboardingDone: Boolean
        get() = p.getBoolean("onboard", false)
        set(v) { p.edit().putBoolean("onboard", v).apply(); bump() }

    // ---- Canli ses (ERHANAİ) ----
    private fun b(k: String, d: Boolean) = p.getBoolean(k, d)
    private fun setB(k: String, v: Boolean) { p.edit().putBoolean(k, v).apply(); bump() }
    private fun f(k: String, d: Float) = p.getFloat(k, d)
    private fun setF(k: String, v: Float) { p.edit().putFloat(k, v).apply(); bump() }
    private fun s(k: String, d: String) = p.getString(k, d) ?: d
    private fun setS(k: String, v: String) { p.edit().putString(k, v).apply(); bump() }

    /** Tek canli model. Varsayilan: ucretsiz katmanda RPM/RPD siniri gorunmeyen native-audio "latest" takma adi. */
    var liveModel: String get() = s("live_model", DEFAULT_LIVE_MODEL); set(v) = setS("live_model", v)
    var assistantVolume: Float get() = f("asst_vol", 1f); set(v) = setF("asst_vol", v)
    var backgroundListen: Boolean get() = b("bg_listen", true); set(v) = setB("bg_listen", v)
    var notifTranscript: Boolean get() = b("notif_tr", true); set(v) = setB("notif_tr", v)
    var sfxOn: Boolean get() = b("sfx", true); set(v) = setB("sfx", v)
    var sfxVolume: Float get() = f("sfx_vol", 0.2f); set(v) = setF("sfx_vol", v)
    var humOn: Boolean get() = b("hum", false); set(v) = setB("hum", v)
    var thinkingSound: Boolean get() = b("think_snd", true); set(v) = setB("think_snd", v)
    var haptics: Boolean get() = b("haptics", true); set(v) = setB("haptics", v)
    var nameOnly: Boolean get() = b("name_only", false); set(v) = setB("name_only", v)
    var highQuality: Boolean get() = b("hq", true); set(v) = setB("hq", v)
    var replyLanguage: String get() = s("lang", "tr"); set(v) = setS("lang", v)
    var storyMode: Boolean get() = b("story", false); set(v) = setB("story", v)
    var activeChip: String get() = s("chip", "erhanai"); set(v) = setS("chip", v)
    var chipsJson: String get() = s("chips_json", ""); set(v) = setS("chips_json", v)
    var googleSearchInLive: Boolean get() = b("live_search", true); set(v) = setB("live_search", v)

    companion object {
        const val DEFAULT_LIVE_MODEL = "gemini-2.5-flash-native-audio-latest"
    }
}
