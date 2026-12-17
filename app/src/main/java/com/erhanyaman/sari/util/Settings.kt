package com.erhanyaman.sari.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Gizli olmayan ayarlar (tema, model adi, ses tercihleri). Gizli bilgiler SecureStore'da. */
class Settings(context: Context) {
    private val p = context.getSharedPreferences("sari_settings", Context.MODE_PRIVATE)
    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes

    /** Ham tercih deposu (kucuk bayraklar icin). */
    val raw get() = p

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
        get() = p.getBoolean("onboard2", false)
        set(v) { p.edit().putBoolean("onboard2", v).apply(); bump() }

    // ---- Canli ses (EROAİ) ----
    private fun b(k: String, d: Boolean) = p.getBoolean(k, d)
    private fun setB(k: String, v: Boolean) { p.edit().putBoolean(k, v).apply(); bump() }
    private fun f(k: String, d: Float) = p.getFloat(k, d)
    private fun setF(k: String, v: Float) { p.edit().putFloat(k, v).apply(); bump() }
    private fun s(k: String, d: String) = p.getString(k, d) ?: d
    private fun setS(k: String, v: String) { p.edit().putString(k, v).apply(); bump() }

    /** Tek canli model. Varsayilan: ucretsiz katmanda RPM/RPD siniri gorunmeyen native-audio "latest" takma adi. */
    var liveModel: String get() = s("live_model", DEFAULT_LIVE_MODEL); set(v) = setS("live_model", v)
    var assistantVolume: Float get() = f("asst_vol", 1f); set(v) = setF("asst_vol", v)
    // Varsayilan KAPALI: uygulamadan cikinca/kapatinca dinleme biter, uygulama arka planda kendi kendine calismaz
    var backgroundListen: Boolean get() = b("bg_listen2", false); set(v) = setB("bg_listen2", v)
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
    var activeChip: String get() = s("chip", "erhan"); set(v) = setS("chip", v)
    var chipsJson: String get() = s("chips_json", ""); set(v) = setS("chips_json", v)
    var googleSearchInLive: Boolean get() = b("live_search", true); set(v) = setB("live_search", v)

    var textProvider: String get() = s("text_provider", "auto"); set(v) = setS("text_provider", v)
    var openAiModel: String get() = s("openai_model", ""); set(v) = setS("openai_model", v)
    var claudeModel: String get() = s("claude_model", ""); set(v) = setS("claude_model", v)
    var expertRouting: Boolean get() = b("routing", true); set(v) = setB("routing", v)
    var switchWithoutAsking: Boolean get() = b("switch_noask", false); set(v) = setB("switch_noask", v)
    var accent: Long get() = p.getLong("accent2", 0xFF38BDF8); set(v) { p.edit().putLong("accent2", v).apply(); bump() }
    /** Karaktere ozel ses tonu ve hiz carpani (1 = karakterin varsayilani). */
    fun chipPitch(id: String) = f("cp_$id", 1f)
    fun chipSpeed(id: String) = f("cs_$id", 1f)
    fun setChipPitch(id: String, v: Float) = setF("cp_$id", v)
    fun setChipSpeed(id: String, v: Float) = setF("cs_$id", v)
    var voicePitchAdj: Float get() = f("pitch_adj", 1f); set(v) = setF("pitch_adj", v)
    var voiceSpeedAdj: Float get() = f("speed_adj", 1f); set(v) = setF("speed_adj", v)
    var shareTrackersWithAi: Boolean get() = b("share_trackers", false); set(v) = setB("share_trackers", v)
    var userName: String get() = s("user_name", "Erhan"); set(v) = setS("user_name", v)

    var ambienceOn: Boolean get() = b("amb_on", true); set(v) = setB("amb_on", v)
    var ambienceVolume: Float get() = p.getFloat("amb_vol2", 0.10f); set(v) { p.edit().putFloat("amb_vol2", v).apply(); bump() }
    /** Bireysel duyurular icin bu kurulumun kimligi (yoneticiye soylenir). */
    val installId: String get() = s("install_id", "").ifBlank {
        val al = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; val r = java.security.SecureRandom()
        ("ERH-" + (1..6).map { al[r.nextInt(al.length)] }.joinToString("")).also { p.edit().putString("install_id", it).apply() }
    }
    var instantPush: Boolean get() = b("instant_push", true); set(v) = setB("instant_push", v)
    var announceMessages: Boolean get() = b("announce_msgs", true); set(v) = setB("announce_msgs", v)
    var autoAnswer: Boolean get() = b("auto_answer", false); set(v) = setB("auto_answer", v)
    var autoAnswerSeconds: Int get() = p.getInt("auto_answer_s", 5); set(v) { p.edit().putInt("auto_answer_s", v).apply(); bump() }
    var remoteChars: String get() = s("remote_chars", ""); set(v) = setS("remote_chars", v)
    var themeId: String get() = s("theme_id", "klasik_mavi"); set(v) = setS("theme_id", v)
    var animSpeed: Float get() = p.getFloat("anim_speed", 1f); set(v) { p.edit().putFloat("anim_speed", v).apply(); bump() }
    var animIntensity: Float get() = p.getFloat("anim_int", 0.8f); set(v) { p.edit().putFloat("anim_int", v).apply(); bump() }
    var livePreview: Boolean get() = b("live_prev", true); set(v) = setB("live_prev", v)
    var backgroundMode: String get() = s("bg_mode", "theme"); set(v) = setS("bg_mode", v)
    var backgroundDim: Float get() = p.getFloat("bg_dim", 0.35f); set(v) { p.edit().putFloat("bg_dim", v).apply(); bump() }
    var breathe: Boolean get() = b("breathe", true); set(v) = setB("breathe", v)
    var hudRing: Boolean get() = b("hud_ring", true); set(v) = setB("hud_ring", v)
    var deliSfx: Boolean get() = b("deli_sfx", true); set(v) = setB("deli_sfx", v)
    var deliScreenFx: Boolean get() = b("deli_fx", true); set(v) = setB("deli_fx", v)
    var weatherAlerts: Boolean get() = b("wx_alerts", true); set(v) = setB("wx_alerts", v)
    var weatherVoice: Boolean get() = b("wx_voice", true); set(v) = setB("wx_voice", v)
    var storyMusic: Boolean get() = b("story_music", true); set(v) = setB("story_music", v)
    var storyMusicVolume: Float get() = p.getFloat("story_music_vol", 0.10f); set(v) { p.edit().putFloat("story_music_vol", v).apply(); bump() }
    var fmHost: String get() = s("fm_host", "ero"); set(v) = setS("fm_host", v)
    var storeConfig: String get() = s("store_cfg", ""); set(v) = setS("store_cfg", v)
    var fastVoice: Boolean get() = b("fast_voice", true); set(v) = setB("fast_voice", v)
    var autoListen: Boolean get() = b("auto_listen", true); set(v) = setB("auto_listen", v)
    // Net algilama: varsayilan ham ses (PC surumu gibi); yapay yukseltme ve gurultu kapisi kelime uclarini kesiyordu
    var micGain: Float get() = p.getFloat("mic_gain3", 1.0f); set(v) { p.edit().putFloat("mic_gain3", v).apply(); bump() }
    /** Karakter gecis / giris seslerinin seviyesi (0..1). */
    /** Ozel gunlerde uygulama acilirken kisa muzik. */
    var openingMusic: Boolean get() = b("opening_music", true); set(v) = setB("opening_music", v)
    var introVolume: Float get() = p.getFloat("intro_volume", 1f); set(v) { p.edit().putFloat("intro_volume", v).apply(); bump() }
    var noiseGate: Boolean get() = b("noise_gate2", false); set(v) = setB("noise_gate2", v)
    var startupGreeting: Boolean get() = b("startup_greet", true); set(v) = setB("startup_greet", v)
    var greetOnSwitch: Boolean get() = b("greet_switch", true); set(v) = setB("greet_switch", v)
    var updateRemindHours: Int get() = p.getInt("upd_remind_h", 6); set(v) { p.edit().putInt("upd_remind_h", v).apply(); bump() }
    var updateLastRemind: Long get() = p.getLong("upd_last_remind", 0); set(v) { p.edit().putLong("upd_last_remind", v).apply() }
    var updateAnnounced: String get() = s("upd_announced", ""); set(v) = setS("upd_announced", v)

    companion object {
        const val DEFAULT_LIVE_MODEL = "gemini-2.5-flash-native-audio-latest"
    }
}
