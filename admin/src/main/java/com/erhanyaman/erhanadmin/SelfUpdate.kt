package com.erhanyaman.erhanadmin

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** Yonetici uygulamasinin kendi guncellemesi: andro-d deposunun "updates" dalindaki admin.json + imzali APK. */
class SelfUpdate(private val ctx: Context) {
    data class Release(val versionCode: Int, val version: String, val url: String, val size: Long, val sha256: String, val notes: String)

    private val http = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
    private val repo = "yamannerhan/andro-d"
    private val base = "https://raw.githubusercontent.com/$repo/updates/"

    companion object {
        fun parse(json: String, base: String): Release? = runCatching {
            val o = JSONObject(json)
            val apk = o.getString("apk")
            val sha = o.getString("sha256").lowercase()
            if (!apk.endsWith(".apk") || apk.contains("..") || !Regex("[0-9a-f]{64}").matches(sha)) return null
            Release(o.getInt("versionCode"), o.optString("version"), base + apk, o.optLong("size"), sha, o.optString("notes"))
        }.getOrNull()
    }

    suspend fun latest(): Release? = withContext(Dispatchers.IO) {
        val api = Request.Builder().url("https://api.github.com/repos/$repo/contents/admin.json?ref=updates")
            .header("Accept", "application/vnd.github.raw+json").header("User-Agent", "ERHAN-AI-Admin").build()
        val text = runCatching { http.newCall(api).execute().use { if (it.isSuccessful) it.body?.string() else null } }.getOrNull()
            ?: runCatching {
                http.newCall(Request.Builder().url(base + "admin.json?t=" + System.currentTimeMillis() / 60000).header("User-Agent", "ERHAN-AI-Admin").build())
                    .execute().use { if (it.isSuccessful) it.body?.string() else null }
            }.getOrNull() ?: return@withContext null
        parse(text, base)?.takeIf { it.versionCode > BuildConfig.VERSION_CODE }
    }

    /** Indirir ve dogrular (SHA-256, paket adi, surum, imza). Hata metni veya dosya doner. */
    suspend fun download(r: Release): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(ctx.cacheDir, "updates").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
            val f = File(dir, "ERHAN-AI-Yonetici-${r.version}.apk")
            http.newCall(Request.Builder().url(r.url).header("User-Agent", "ERHAN-AI-Admin").build()).execute().use { resp ->
                if (!resp.isSuccessful) error("İndirme hatası ${resp.code}")
                resp.body!!.byteStream().use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            }
            val md = MessageDigest.getInstance("SHA-256")
            f.inputStream().use { i -> val b = ByteArray(65536); while (true) { val n = i.read(b); if (n < 0) break; md.update(b, 0, n) } }
            if (md.digest().joinToString("") { "%02x".format(it) } != r.sha256) { f.delete(); error("Dosya doğrulanamadı (SHA-256).") }
            val pm = ctx.packageManager
            @Suppress("DEPRECATION")
            val flags = if (Build.VERSION.SDK_INT >= 28) android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES else android.content.pm.PackageManager.GET_SIGNATURES
            val info = pm.getPackageArchiveInfo(f.absolutePath, flags) ?: error("APK okunamadı.")
            if (info.packageName != ctx.packageName) { f.delete(); error("Paket adı farklı.") }
            fun certs(i: android.content.pm.PackageInfo): Set<String> {
                @Suppress("DEPRECATION")
                val s = if (Build.VERSION.SDK_INT >= 28) i.signingInfo?.let { if (it.hasMultipleSigners()) it.apkContentsSigners else it.signingCertificateHistory } else i.signatures
                return s.orEmpty().map { c -> MessageDigest.getInstance("SHA-256").digest(c.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
            }
            if (certs(info) != certs(pm.getPackageInfo(ctx.packageName, flags))) { f.delete(); error("İmza farklı; güvenlik için kurulmadı.") }
            f
        }
    }

    fun canInstall() = ctx.packageManager.canRequestPackageInstalls()
    fun openInstallPermission() = ctx.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    fun install(f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
