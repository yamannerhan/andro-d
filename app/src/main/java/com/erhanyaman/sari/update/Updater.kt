package com.erhanyaman.sari.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.Constraints
import androidx.work.NetworkType
import com.erhanyaman.sari.BuildConfig
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.util.Notifier
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * GitHub Releases (yamannerhan/andro-d) uzerinden guncelleme.
 * Etiket bicimi: v1.0.<versionCode>. APK uygulamanin kendi imzasiyla imzalidir, bu yuzden
 * Android silmeden USTUNE kurar (veriler, API key, lisans korunur). Kurulumu kullanici onaylar.
 */
class Updater(private val context: Context, private val http: OkHttpClient) {
    data class Release(val versionCode: Int, val tag: String, val notes: String, val apkUrl: String, val apkSize: Long, val sha256: String = "")

    sealed class State {
        object Idle : State()
        object Checking : State()
        object UpToDate : State()
        data class Available(val r: Release) : State()
        data class Downloading(val r: Release, val progress: Int) : State()
        data class Ready(val r: Release, val file: File) : State()
        data class Error(val msg: String) : State()
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state

    val currentVersion: Int get() = BuildConfig.VERSION_CODE

    /** Son bulunan (kurulmamis) surum. */
    @Volatile var latest: Release? = null
        private set

    /** Hatirlatma zamani geldi mi (kullanicinin sectigi araliga gore). */
    fun reminderDue(): Boolean {
        val s = (context.applicationContext as SariApp).settings
        return System.currentTimeMillis() - s.updateLastRemind >= s.updateRemindHours * 3_600_000L
    }

    fun snooze() { (context.applicationContext as SariApp).settings.updateLastRemind = System.currentTimeMillis() }

    /**
     * Indirilen APK'yi dogrular: boyut, SHA-256 (yayinda varsa), paket adi, surum ve imza sertifikasi
     * kurulu uygulamayla ayni olmali. Aksi halde dosya silinir ve kurulum yapilmaz.
     */
    fun verify(r: Release, f: File): String? {
        if (!f.exists() || f.length() < 100_000) return "Dosya eksik indi."
        if (r.apkSize > 0 && f.length() != r.apkSize) return "Dosya boyutu uyuşmuyor (${f.length()} / ${r.apkSize})."
        if (r.sha256.isNotBlank()) {
            val got = sha256(f)
            if (!got.equals(r.sha256, ignoreCase = true)) return "Dosya doğrulaması başarısız (SHA-256 uyuşmuyor)."
        }
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= 28) android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") android.content.pm.PackageManager.GET_SIGNATURES
        val info = pm.getPackageArchiveInfo(f.absolutePath, flags) ?: return "APK okunamadı."
        if (info.packageName != context.packageName) return "Paket adı farklı (${info.packageName})."
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else @Suppress("DEPRECATION") info.versionCode
        if (code <= currentVersion) return "İndirilen sürüm daha yeni değil ($code)."
        val mine = certs(pm.getPackageInfo(context.packageName, flags))
        val theirs = certs(info)
        if (theirs.isEmpty() || mine.isEmpty() || theirs != mine) return "İmza uygulamanınkiyle aynı değil; güvenlik nedeniyle kurulmadı."
        return null
    }

    private fun certs(i: android.content.pm.PackageInfo): Set<String> {
        val sigs = if (Build.VERSION.SDK_INT >= 28) i.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory }
        else @Suppress("DEPRECATION") i.signatures
        return sigs.orEmpty().map { hex(java.security.MessageDigest.getInstance("SHA-256").digest(it.toByteArray())) }.toSet()
    }

    private fun sha256(f: File): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        f.inputStream().use { inp -> val b = ByteArray(64 * 1024); while (true) { val n = inp.read(b); if (n < 0) break; md.update(b, 0, n) } }
        return hex(md.digest())
    }

    /** En yeni surum: depodaki guncelleme kanali (updates dali) ve GitHub Releases'ten hangisi daha yeniyse. */
    suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        var err: Exception? = null
        val a = try { fetchManifest() } catch (e: Exception) { err = e; null }
        // GitHub Releases yalnizca guncelleme kanali okunamazsa denenir (API istek sinirini harcamasin)
        val b = if (a != null) null else try { fetchRelease() } catch (e: Exception) { if (err == null) err = e; null }
        val best = listOfNotNull(a, b).maxByOrNull { it.versionCode }
        if (best == null && err != null && a == null && b == null) throw err!!
        best
    }

    /** updates dalindaki update.json: {versionCode, version, notes, apk, size, sha256} */
    private fun fetchManifest(): Release? {
        val base = "https://raw.githubusercontent.com/${BuildConfig.UPDATE_REPO}/updates/"
        // Once onbellegi olmayan GitHub API (yeni surum aninda gorulur), olmazsa raw
        runCatching {
            val api = Request.Builder().url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/contents/update.json?ref=updates")
                .header("Accept", "application/vnd.github.raw+json").header("User-Agent", "ERHAN-AI-Android").build()
            http.newCall(api).execute().use { r -> if (r.isSuccessful) parseManifest(r.body?.string() ?: "", base)?.let { return it } }
        }
        val req = Request.Builder().url(base + "update.json?t=" + System.currentTimeMillis() / 60_000).header("User-Agent", "ERHAN-AI-Android")
            .header("Cache-Control", "no-cache").build()
        http.newCall(req).execute().use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw Exception("güncelleme sunucusu yanıt vermedi (${r.code})")
            return parseManifest(r.body?.string() ?: "", base)
        }
    }

    private fun fetchRelease(): Release? {
        val req = Request.Builder().url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json").header("User-Agent", "SARI-Android").build()
        http.newCall(req).execute().use { r ->
            if (r.code == 404) return null
            if (!r.isSuccessful) throw Exception("güncelleme sunucusu yanıt vermedi (${r.code})")
            val o = JSONObject(r.body?.string() ?: "{}")
            val tag = o.optString("tag_name")
            val code = tag.substringAfterLast('.').toIntOrNull() ?: return null
            val assets = o.optJSONArray("assets")
            var url = ""; var size = 0L; var digest = ""
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val n = a.optString("name")
                if (n.endsWith(".apk") && !n.contains("debug")) { url = a.optString("browser_download_url"); size = a.optLong("size"); digest = a.optString("digest") }
            }
            if (url.isBlank()) return null
            val body = o.optString("body")
            return Release(code, tag, cleanNotes(body), url, size, shaOf(body, digest))
        }
    }

    suspend fun check(): State {
        _state.value = State.Checking
        val s = try {
            val r = fetchLatest()
            if (r != null && r.versionCode > currentVersion) {
                (context.applicationContext as SariApp).inbox.message("guncelleme", "EROAİ için yeni güncelleme hazır",
                    "Sürüm ${r.tag.removePrefix("v")}. Yüklemek için Güncelle'ye dokun.\n${r.notes.take(400)}", action = "update", key = "upd:${r.tag}")
                latest = r
                State.Available(r)
            } else State.UpToDate
        } catch (e: Exception) {
            State.Error("Güncelleme kontrol edilemedi: ${e.message}")
        }
        _state.value = s
        return s
    }

    suspend fun download(r: Release): State = withContext(Dispatchers.IO) {
        try {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            dir.listFiles()?.forEach { it.delete() }
            val f = File(dir, "SARI-${r.tag}.apk")
            http.newCall(Request.Builder().url(r.apkUrl).header("User-Agent", "SARI-Android").build()).execute().use { resp ->
                if (!resp.isSuccessful) throw Exception("İndirme hatası ${resp.code}")
                val body = resp.body ?: throw Exception("Boş yanıt")
                val total = body.contentLength().takeIf { it > 0 } ?: r.apkSize
                body.byteStream().use { input ->
                    f.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var read = 0L
                        var lastPct = -1
                        while (true) {
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            read += n
                            val pct = if (total > 0) (read * 100 / total).toInt() else 0
                            if (pct != lastPct) { lastPct = pct; _state.value = State.Downloading(r, pct) }
                        }
                    }
                }
            }
            verify(r, f)?.let { f.delete(); throw Exception(it) }
            (context.applicationContext as SariApp).inbox.notify("indirme", "Güncelleme indirildi ve doğrulandı", "Sürüm ${r.tag.removePrefix("v")} kurulmaya hazır.", key = "dl:${r.tag}")
            State.Ready(r, f).also { _state.value = it }
        } catch (e: Exception) {
            (context.applicationContext as SariApp).inbox.notify("hata", "Güncelleme indirilemedi", e.message ?: "")
            State.Error("Güncelleme indirilemedi: ${e.message}").also { _state.value = it }
        }
    }

    fun canInstall(): Boolean = Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission() {
        context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** Android'in kendi kurulum onay ekranini acar. */
    fun install(file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
        val i = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(i)
    }

    companion object {
        fun schedule(ctx: Context) {
            val wm = WorkManager.getInstance(ctx)
            wm.cancelUniqueWork("sari_update_check")
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            wm.enqueueUniquePeriodicWork("erhan_update_check_v2", ExistingPeriodicWorkPolicy.UPDATE, req)
        }

        /** Guncelleme kanali bildirimini okur; eksik/bozuksa null. */
        fun parseManifest(json: String, base: String): Release? = runCatching {
            val o = JSONObject(json)
            val code = o.getInt("versionCode")
            val apk = o.getString("apk")
            if (!apk.endsWith(".apk") || apk.contains("..")) return null
            val url = if (apk.startsWith("https://")) apk else base + apk
            val sha = o.optString("sha256").lowercase()
            if (!Regex("[0-9a-f]{64}").matches(sha)) return null // ozetsiz dosya kurulmaz
            Release(code, "v" + o.optString("version", "1.0.$code"), o.optString("notes"), url, o.optLong("size"), sha)
        }.getOrNull()

        fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }

        /** Yayin notundaki "SHA256: ..." satirini veya GitHub'in "sha256:..." ozetini okur. */
        fun shaOf(body: String, digest: String = ""): String {
            Regex("SHA-?256\\W*([0-9a-fA-F]{64})", RegexOption.IGNORE_CASE).find(body)?.let { return it.groupValues[1].lowercase() }
            if (digest.startsWith("sha256:") && digest.length == 71) return digest.substring(7).lowercase()
            return ""
        }

        /** Kullaniciya gosterilen notlardan teknik satirlari (ozet, imza) cikarir. */
        fun cleanNotes(body: String) = body.lines().filterNot { Regex("SHA-?256|sertifika|certificate", RegexOption.IGNORE_CASE).containsMatchIn(it) }.joinToString("\n").trim()
    }
}

class UpdateWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SariApp
        if (!app.settings.autoUpdateCheck) return Result.success()
        val s = app.updater.check()
        if (s is Updater.State.Available && app.updater.reminderDue()) {
            app.updater.snooze()
            Notifier.show(applicationContext, 9001, "EROAİ güncellemesi var", "Yeni sürüm ${s.r.tag.removePrefix("v")}. Güncellemek için dokun.", Notifier.CH_UPDATE)
        }
        return Result.success()
    }
}
