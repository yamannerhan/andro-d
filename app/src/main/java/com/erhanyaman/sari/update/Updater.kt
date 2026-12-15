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
    data class Release(val versionCode: Int, val tag: String, val notes: String, val apkUrl: String, val apkSize: Long)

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

    suspend fun fetchLatest(): Release? = withContext(Dispatchers.IO) {
        val req = Request.Builder().url("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
            .header("Accept", "application/vnd.github+json").header("User-Agent", "SARI-Android").build()
        http.newCall(req).execute().use { r ->
            if (r.code == 404) return@withContext null
            if (!r.isSuccessful) throw Exception("güncelleme sunucusu yanıt vermedi (${r.code})")
            val o = JSONObject(r.body?.string() ?: "{}")
            val tag = o.optString("tag_name")
            val code = tag.substringAfterLast('.').toIntOrNull() ?: return@withContext null
            val assets = o.optJSONArray("assets")
            var url = ""; var size = 0L
            if (assets != null) for (i in 0 until assets.length()) {
                val a = assets.getJSONObject(i)
                val n = a.optString("name")
                if (n.endsWith(".apk") && !n.contains("debug")) { url = a.optString("browser_download_url"); size = a.optLong("size") }
            }
            if (url.isBlank()) return@withContext null
            Release(code, tag, o.optString("body"), url, size)
        }
    }

    suspend fun check(): State {
        _state.value = State.Checking
        val s = try {
            val r = fetchLatest()
            if (r != null && r.versionCode > currentVersion) {
                (context.applicationContext as SariApp).inbox.message("guncelleme", "ERHAN AI için yeni güncelleme hazır",
                    "Sürüm ${r.tag.removePrefix("v")}. Yüklemek için Güncelle'ye dokun.\n${r.notes.take(400)}", action = "update", key = "upd:${r.tag}")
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
            (context.applicationContext as SariApp).inbox.notify("indirme", "Güncelleme indirildi", "Sürüm ${r.tag.removePrefix("v")} kurulmaya hazır.", key = "dl:${r.tag}")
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
            val req = PeriodicWorkRequestBuilder<UpdateWorker>(12, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("sari_update_check", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}

class UpdateWorker(ctx: Context, p: WorkerParameters) : CoroutineWorker(ctx, p) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SariApp
        if (!app.settings.autoUpdateCheck) return Result.success()
        val s = app.updater.check()
        if (s is Updater.State.Available) {
            Notifier.show(applicationContext, 9001, "ERHAN AI güncellemesi var", "Yeni sürüm ${s.r.tag.removePrefix("v")}. Mesaj kutuna bak.", Notifier.CH_UPDATE)
        }
        return Result.success()
    }
}
