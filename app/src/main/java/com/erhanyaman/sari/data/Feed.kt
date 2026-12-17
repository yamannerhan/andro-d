package com.erhanyaman.sari.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.erhanyaman.sari.BuildConfig
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.update.Updater
import com.erhanyaman.sari.util.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Yonetici duyurulari (lisans deposundaki messages.json) ve guncelleme denetimi.
 * Uygulama aciksa her 45 sn'de, kapaliyken WorkManager ile ~15 dk'da bir bakilir.
 */
class Feed(private val app: SariApp) {
    data class Msg(val id: String, val title: String, val body: String, val time: Long, val chip: String, val expires: Long, val to: String = "", val key: String = "")

    /** Ana ekranda gosterilecek guncelleme teklifi. */
    val updateOffer = MutableStateFlow<Updater.Release?>(null)
    private var loop: Job? = null
    private var lastUpdateCheck = 0L
    private var lastSync = 0L

    fun onForeground() {
        loop?.cancel()
        lastUpdateCheck = 0L; lastSync = 0L // uygulama her one gelince guncelleme hemen kontrol edilir
        loop = app.scope.launch {
            while (isActive) {
                runCatching { pollMessages(foreground = true) }
                val now = System.currentTimeMillis()
                if (now - lastUpdateCheck > 2 * 60_000L) { lastUpdateCheck = now; runCatching { checkUpdate() } }
                if (now - lastSync > 5 * 60_000L) { lastSync = now; runCatching { syncCharacters() }; runCatching { syncStore() }; runCatching { Sounds.sync(app) }
                    runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.license.fetchRegistry(app.license.repo) } }
                    runCatching { com.erhanyaman.sari.shop.Shop.sync(app) } }
                delay(45_000)
            }
        }
    }

    fun onBackground() { loop?.cancel(); loop = null }

    suspend fun checkUpdate() {
        if (!app.settings.autoUpdateCheck) return
        val st = app.updater.check()
        if (st is Updater.State.Available) {
            val r = st.r
            val first = app.settings.updateAnnounced != r.tag
            if (first || app.updater.reminderDue()) {
                app.settings.updateAnnounced = r.tag
                app.updater.snooze()
                updateOffer.value = r
                val text = "EROAİ için yeni bir güncelleme geldi, sürüm ${r.tag.removePrefix("v")}. Ekrandaki Güncelle düğmesine basarsan hemen kurarım."
                if (app.voice.active) app.voice.sayNotice(text) else app.voice.announce(text)
            }
        }
    }

    companion object {
        fun parse(json: String): List<Msg> = runCatching {
            val a = JSONObject(json).optJSONArray("messages") ?: return emptyList()
            (0 until a.length()).mapNotNull { i ->
                val o = a.optJSONObject(i) ?: return@mapNotNull null
                val id = o.optString("id"); if (id.isBlank()) return@mapNotNull null
                Msg(id, o.optString("title"), o.optString("body"), o.optLong("time"), o.optString("chip"), o.optLong("expires"), o.optString("to"))
            }
        }.getOrDefault(emptyList())

        fun forMe(to: String, myId: String): Boolean = to.isBlank() || to.split(',', ' ', ';').map { it.trim().uppercase() }.filter { it.isNotBlank() }.contains(myId.uppercase())

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<FeedWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("erhan_feed", ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }

    /** Premium paketleri ve destek numarasi (config.json). */
    suspend fun syncStore() = withContext(Dispatchers.IO) {
        val repo = BuildConfig.LICENSE_REPO
        val api = Request.Builder().url("https://api.github.com/repos/$repo/contents/config.json")
            .header("Accept", "application/vnd.github.raw+json").header("User-Agent", "ERHAN-AI-Android").build()
        val body = runCatching { app.http.newCall(Request.Builder().url("https://raw.githubusercontent.com/$repo/main/config.json?t=${System.currentTimeMillis() / 60_000}").build()).execute().use { r -> if (r.isSuccessful) r.body?.string() else if (r.code == 404) "" else null } }.getOrNull()
            ?: runCatching { app.http.newCall(api).execute().use { r -> if (r.isSuccessful) r.body?.string() else if (r.code == 404) "" else null } }.getOrNull()
            ?: runCatching { app.http.newCall(Request.Builder().url("https://raw.githubusercontent.com/$repo/main/config.json?t=${System.currentTimeMillis() / 60_000}").build()).execute()
                .use { r -> if (r.isSuccessful) r.body?.string() else if (r.code == 404) "" else null } }.getOrNull() ?: return@withContext
        if (body != app.settings.storeConfig) { app.settings.storeConfig = body; Season.load(app) }
    }

    /** Yoneticinin yayinladigi karakterleri (characters.json) alir. */
    suspend fun syncCharacters() = withContext(Dispatchers.IO) {
        val repo = BuildConfig.LICENSE_REPO
        val api = Request.Builder().url("https://api.github.com/repos/$repo/contents/characters.json")
            .header("Accept", "application/vnd.github.raw+json").header("User-Agent", "ERHAN-AI-Android").build()
        val body = runCatching { app.http.newCall(Request.Builder().url("https://raw.githubusercontent.com/$repo/main/characters.json?t=${System.currentTimeMillis() / 60_000}").build()).execute().use { r -> if (r.isSuccessful) r.body?.string() else if (r.code == 404) "" else null } }.getOrNull()
            ?: runCatching { app.http.newCall(api).execute().use { r -> if (r.isSuccessful) r.body?.string() else if (r.code == 404) "" else null } }.getOrNull()
            ?: runCatching { app.http.newCall(Request.Builder().url("https://raw.githubusercontent.com/$repo/main/characters.json?t=${System.currentTimeMillis() / 60_000}").build()).execute()
                .use { r -> if (r.isSuccessful) r.body?.string() else if (r.code == 404) "" else null } }.getOrNull() ?: return@withContext
        if (body != app.settings.remoteChars) withContext(Dispatchers.Main) { app.chips.setRemote(body) }
    }

    /** Yeni duyurulari mesaj kutusuna koyar; uygulama aciksa sesle de okur. */
    suspend fun pollMessages(foreground: Boolean): Int = withContext(Dispatchers.IO) {
        val repo = BuildConfig.LICENSE_REPO
        val req = Request.Builder().url("https://raw.githubusercontent.com/$repo/main/messages.json?t=${System.currentTimeMillis() / 15_000}")
            .header("User-Agent", "ERHAN-AI-Android").header("Cache-Control", "no-cache").build()
        val body = app.http.newCall(req).execute().use { if (!it.isSuccessful) return@withContext 0; it.body?.string() ?: "" }
        val now = System.currentTimeMillis()
        var n = 0
        parse(body).forEach { m -> if (deliver(m, foreground)) n++ }
        n
    }

    /** Duyuruyu bir kez gosterir (mesaj kutusu + bildirim/ses). Gosterildiyse true. */
    @Synchronized
    fun deliver(m: Msg, foreground: Boolean): Boolean {
        val now = System.currentTimeMillis()
        if (m.expires != 0L && m.expires < now) return false
        if (app.inbox.wasShown("msg:" + m.id)) return false
        if (m.chip.isNotBlank() && m.chip != "*" && app.chips.byId(m.chip) == null) return false
        // Bireysel duyuru: yalnizca hedef cihaz kimligine
        if (!forMe(m.to, app.settings.installId)) return false
        // Yoneticinin bu cihaza gonderdigi lisans: otomatik etkinlestirilir (yalniz bu cihaza ozel mesajlarda)
        if (m.key.isNotBlank() && m.to.isNotBlank()) app.scope.launch {
            val r = runCatching { app.license.redeemPromo(m.key) }.getOrElse { "Lisans etkinleştirilemedi: ${it.message}" }
            app.inbox.message("premium", "👑 Lisansın etkinleştirildi", "${m.body}\n$r".trim(), key = "lic:" + m.id)
            if (app.voice.active) app.voice.sayNotice("Müjde! Premium lisansın yönetici tarafından etkinleştirildi.")
        }
        app.inbox.message("duyuru", m.title.ifBlank { "EROAİ duyurusu" }, m.body, key = "msg:" + m.id)
        Notifier.show(app, 9100 + (m.id.hashCode() and 0xFF), m.title.ifBlank { "EROAİ" }, m.body, Notifier.CH_UPDATE)
        if (foreground && app.voice.active) app.voice.sayNotice("Yeni duyuru: ${m.title}. ${m.body}")
        return true
    }
}

class FeedWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SariApp
        runCatching { app.feed.pollMessages(foreground = app.inForeground) }
        runCatching { app.push.pollOnce() }
        if (app.settings.instantPush) com.erhanyaman.sari.data.PushService.start(app)
        return Result.success()
    }
}
