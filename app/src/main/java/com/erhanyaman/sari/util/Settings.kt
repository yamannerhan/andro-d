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
}
