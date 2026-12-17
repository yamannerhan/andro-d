package com.erhanyaman.sari

import android.app.Application
import com.erhanyaman.sari.ai.GeminiClient
import com.erhanyaman.sari.apps.AppRepository
import com.erhanyaman.sari.email.EmailHelper
import com.erhanyaman.sari.license.LicenseManager
import com.erhanyaman.sari.memory.SariDatabase
import com.erhanyaman.sari.messaging.Messaging
import com.erhanyaman.sari.phone.PhoneCore
import com.erhanyaman.sari.security.SecureStore
import com.erhanyaman.sari.update.Updater
import com.erhanyaman.sari.util.Logger
import com.erhanyaman.sari.util.Notifier
import com.erhanyaman.sari.util.Settings
import com.erhanyaman.sari.live.ChipStore
import com.erhanyaman.sari.live.Sfx
import com.erhanyaman.sari.live.ToolBox
import com.erhanyaman.sari.live.VoiceSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Basit elle bagimlilik enjeksiyonu (Hilt yerine; tek modul, daha az derleme riski). */
class SariApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    lateinit var db: SariDatabase; private set
    lateinit var settings: Settings; private set
    lateinit var secure: SecureStore; private set
    val control by lazy { com.erhanyaman.sari.phone.AppControl(this) }
    val ambience by lazy { com.erhanyaman.sari.live.Ambience(this) }
    val feed by lazy { com.erhanyaman.sari.data.Feed(this) }
    val push by lazy { com.erhanyaman.sari.data.PushClient(this) }
    /** Karakter kullanilabilir mi: Premium seri anahtar VEYA karakter/sureli kart. */
    fun canUse(chip: com.erhanyaman.sari.live.Chip): Boolean =
        if (chip.locked) false
        else if (chip.exclusive) passes.allowsExclusive(chip.id)
        else com.erhanyaman.sari.license.FreeMode.active || com.erhanyaman.sari.premium.PremiumRules.canUse(chip, license.status.value) || passes.allows(chip.id)
    val passes by lazy { com.erhanyaman.sari.license.Passes(secure, http, BuildConfig.LICENSE_REPO) }
    lateinit var logger: Logger; private set
    lateinit var http: OkHttpClient; private set
    lateinit var gemini: GeminiClient; private set
    lateinit var license: LicenseManager; private set
    lateinit var apps: AppRepository; private set
    lateinit var phone: PhoneCore; private set
    lateinit var voice: VoiceSession; private set
    lateinit var chips: ChipStore; private set
    lateinit var tools: ToolBox; private set
    lateinit var sfx: Sfx; private set
    val clips by lazy { com.erhanyaman.sari.live.Clips(this) }
    val radio by lazy { com.erhanyaman.sari.live.Radio(this) }
    val music by lazy { com.erhanyaman.sari.live.Music(this) }
    lateinit var textAI: com.erhanyaman.sari.ai.TextAI; private set
    lateinit var trackers: com.erhanyaman.sari.data.Trackers; private set
    lateinit var inbox: com.erhanyaman.sari.data.Inbox; private set
    lateinit var chatgpt: com.erhanyaman.sari.ai.ChatGptAccount; private set
    lateinit var brain: com.erhanyaman.sari.ai.Brain; private set
    lateinit var messaging: Messaging; private set
    lateinit var email: EmailHelper; private set
    lateinit var updater: Updater; private set

    @Volatile var inForeground = false

    override fun onCreate() {
        super.onCreate()
        db = SariDatabase.create(this)
        inbox = com.erhanyaman.sari.data.Inbox(this)
        settings = Settings(this)
        secure = SecureStore(this)
        logger = Logger(db.dao())
        http = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .pingInterval(20, TimeUnit.SECONDS)
            .build()
        gemini = GeminiClient(http, secure, settings, logger)
        // 1.0.44: eski sabit modeller (2.0/2.5) kaldirildi; ortam muzigi ilk acilista %10
        if (!settings.raw.getBoolean("mig_044", false)) {
            if (settings.model.contains("2.5") || settings.model.contains("2.0") || settings.model.contains("1.5")) settings.model = ""
            settings.ambienceVolume = 0.10f
            settings.raw.edit().putBoolean("mig_044", true).apply()
        }
        // 1.0.50: hikaye fon muzigi acik ve %10
        if (!settings.raw.getBoolean("mig_050", false)) {
            settings.storyMusic = true; settings.storyMusicVolume = 0.10f
            settings.raw.edit().putBoolean("mig_050", true).apply()
        }
        com.erhanyaman.sari.license.FreeMode.init(this)
        license = LicenseManager(secure, http, BuildConfig.LICENSE_REPO)
        license.passes = passes
        license.deviceId = settings.installId
        license.onActivated = { kind, id, label -> com.erhanyaman.sari.data.Usage.report(this, kind, id, label) }
        apps = AppRepository(this, db.dao())
        phone = PhoneCore(this)
        messaging = Messaging(this, db.dao())
        email = EmailHelper(this)
        updater = Updater(this, http)
        chips = ChipStore(settings)
        sfx = Sfx(this, settings)
        tools = ToolBox(this)
        chatgpt = com.erhanyaman.sari.ai.ChatGptAccount(this, http, secure, logger)
        textAI = com.erhanyaman.sari.ai.TextAI(http, secure, settings, gemini, logger, chatgpt)
        trackers = com.erhanyaman.sari.data.Trackers(this)
        voice = VoiceSession(this)
        brain = com.erhanyaman.sari.ai.Brain(this)
        Notifier.createChannels(this)
        Updater.schedule(this)
        com.erhanyaman.sari.data.Feed.schedule(this)
        com.erhanyaman.sari.data.Weather.schedule(this)
        com.erhanyaman.sari.data.Matches.schedule(this)
        com.erhanyaman.sari.data.Matches.start(this)
        com.erhanyaman.sari.shop.Shop.init(this)
        com.erhanyaman.sari.shop.Level.init(this)
        // Uygulamada gecirilen sure: dakikada 2 XP (gunde en fazla 240)
        scope.launch { while (true) { kotlinx.coroutines.delay(60_000); if (inForeground) com.erhanyaman.sari.shop.Level.add(this@SariApp, 2, "süre", "time", 240) } }
        com.erhanyaman.sari.data.Season.load(this)
        // Karakter degisince fon muzigi otomatik durur
        scope.launch {
            var last = chips.active.value.id
            chips.active.collect { c -> if (c.id != last) { last = c.id; music.stopBackground() } }
        }
        scope.launch {
            runCatching { license.refresh() }.onFailure { logger.log("lisans", "Kontrol hatası: ${it.message}") }
        }
    }
}
