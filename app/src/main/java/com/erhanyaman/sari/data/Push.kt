package com.erhanyaman.sari.data

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.erhanyaman.sari.R
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.license.LicenseCodec
import com.erhanyaman.sari.util.Notifier
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Anlik duyurular: yonetici uygulamasi mesaji Ed25519 ile IMZALAR ve ntfy.sh konusuna gonderir;
 * uygulama acik bir baglantiyla dinler ve yalnizca gecerli imzali mesajlari gosterir (sahte mesaj kabul edilmez).
 */
object PushCodec {
    const val TOPIC = "erhanai-7a33cefb09f5ce6b2806"
    const val SERVER = "https://ntfy.sh"

    fun canonical(o: JSONObject) = listOf("id", "time", "title", "body", "chip", "to").joinToString("\n") { o.opt(it)?.toString() ?: "" } +
        (o.optString("key").takeIf { it.isNotBlank() }?.let { "\nkey:$it" } ?: "")

    /** Gecerli imzali duyuruyu Feed.Msg'e cevirir; imza yoksa/bozuksa null. */
    fun verify(json: String, keys: List<String> = LicenseCodec.TRUSTED): Feed.Msg? = runCatching {
        val o = JSONObject(json)
        val sig = LicenseCodec.hexToBytes(o.getString("sig"))
        val msg = canonical(o).toByteArray(Charsets.UTF_8)
        if (keys.none { LicenseCodec.verify(LicenseCodec.hexToBytes(it), msg, sig) }) return null
        Feed.Msg(o.getString("id"), o.optString("title"), o.optString("body"), o.optLong("time"), o.optString("chip"), o.optLong("expires"), o.optString("to"), o.optString("key"))
    }.getOrNull()

    /** ntfy JSON akisindaki bir satirdan bizim mesaj govdesini cikarir. */
    fun fromNtfyLine(line: String): String? = runCatching {
        val o = JSONObject(line)
        if (o.optString("event") != "message") null else o.optString("message").takeIf { it.isNotBlank() }
    }.getOrNull()
}

class PushClient(private val app: SariApp) {
    private var job: Job? = null
    private val http = app.http.newBuilder().readTimeout(0, TimeUnit.SECONDS).pingInterval(30, TimeUnit.SECONDS).build()

    fun start() {
        if (job?.isActive == true) return
        job = app.scope.launch {
            var wait = 2000L
            // Kacirilanlar: son 12 saat
            var since = "12h"
            while (isActive) {
                try {
                    val req = Request.Builder().url("${PushCodec.SERVER}/${PushCodec.TOPIC}/json?since=$since").header("User-Agent", "ERHAN-AI-Android").build()
                    http.newCall(req).execute().use { r ->
                        if (!r.isSuccessful) throw java.io.IOException("ntfy ${r.code}")
                        wait = 2000L
                        val src = r.body!!.source()
                        while (isActive) {
                            val line = src.readUtf8Line() ?: break
                            runCatching { JSONObject(line).optString("id").takeIf { it.isNotBlank() }?.let { since = it } }
                            PushCodec.fromNtfyLine(line)?.let { body -> PushCodec.verify(body)?.let { app.feed.deliver(it, foreground = app.inForeground) } }
                        }
                    }
                } catch (e: Exception) {
                    app.logger.log("bildirim", "Anlık bağlantı koptu: ${e.message}")
                }
                delay(wait); wait = (wait * 2).coerceAtMost(60_000L)
            }
        }
    }

    fun stop() { job?.cancel(); job = null }

    /** Arka plan icin tek seferlik toplama (WorkManager). */
    fun pollOnce() {
        val req = Request.Builder().url("${PushCodec.SERVER}/${PushCodec.TOPIC}/json?poll=1&since=12h").header("User-Agent", "ERHAN-AI-Android").build()
        app.http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return
            r.body?.string().orEmpty().lines().forEach { line ->
                PushCodec.fromNtfyLine(line)?.let { body -> PushCodec.verify(body)?.let { app.feed.deliver(it, foreground = app.inForeground) } }
            }
        }
    }
}

/** Uygulama kapaliyken de duyurulari aninda almak icin hafif on plan servisi (sessiz bildirim). */
class PushService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val app = application as SariApp
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("push_bg", "Anlık bildirim bağlantısı", NotificationManager.IMPORTANCE_MIN).apply { setShowBadge(false) })
        val n: Notification = NotificationCompat.Builder(this, "push_bg").setSmallIcon(R.drawable.ic_mic)
            .setContentTitle("EROAİ").setContentText("Duyurular anında alınıyor").setPriority(NotificationCompat.PRIORITY_MIN).setOngoing(true).build()
        runCatching {
            if (Build.VERSION.SDK_INT >= 34) startForeground(7301, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE) else startForeground(7301, n)
        }.onFailure { stopSelf(); return START_NOT_STICKY }
        app.push.start()
        return START_STICKY
    }

    override fun onDestroy() { (application as SariApp).push.stop(); super.onDestroy() }

    companion object {
        fun start(ctx: Context) = runCatching {
            val i = Intent(ctx, PushService::class.java)
            if (Build.VERSION.SDK_INT >= 26) ctx.startForegroundService(i) else ctx.startService(i)
        }
        fun stop(ctx: Context) = runCatching { ctx.stopService(Intent(ctx, PushService::class.java)) }
    }
}
