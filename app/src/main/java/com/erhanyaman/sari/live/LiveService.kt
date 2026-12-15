package com.erhanyaman.sari.live

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.R
import com.erhanyaman.sari.SariApp

/**
 * Gorunur on plan servisi (mikrofon turu): konusma surerken bildirimde durum gosterilir.
 * Android'in izin verdigi tek arka plan dinleme yolu budur; kullanici "Durdur" ile her an kapatabilir.
 */
class LiveService : Service() {
    companion object {
        const val CH = "erhanai_canli"
        const val ID = 4242
        const val ACTION_STOP = "com.erhanyaman.sari.STOP_LIVE"

        private var lastUpdate = 0L

        fun update(ctx: Context) {
            val app = ctx.applicationContext as SariApp
            if (!app.voice.active) return
            val now = System.currentTimeMillis()
            if (now - lastUpdate < 700) return
            lastUpdate = now
            runCatching { ctx.getSystemService(NotificationManager::class.java).notify(ID, build(ctx)) }
        }

        fun build(ctx: Context): Notification {
            val app = ctx.applicationContext as SariApp
            if (Build.VERSION.SDK_INT >= 26) {
                ctx.getSystemService(NotificationManager::class.java)
                    .createNotificationChannel(NotificationChannel(CH, "ERHAN AI canlı konuşma", NotificationManager.IMPORTANCE_LOW))
            }
            val chip = app.chips.active.value
            val open = PendingIntent.getActivity(ctx, 1, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            val stop = PendingIntent.getService(ctx, 2, Intent(ctx, LiveService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE)
            val b = NotificationCompat.Builder(ctx, CH)
                .setSmallIcon(R.drawable.ic_mic)
                .setContentTitle(chip.name)
                .setOngoing(true)
                .setSilent(true)
                .setContentIntent(open)
                .addAction(0, "Durdur", stop)
            if (app.settings.notifTranscript) {
                val last = app.voice.lines.value.lastOrNull()?.text.orEmpty()
                b.setContentText(app.voice.state.value.label.lowercase().replaceFirstChar { it.uppercase() } + if (last.isNotBlank()) " · $last" else "")
                b.setStyle(NotificationCompat.BigTextStyle().bigText(app.voice.state.value.label + "\n" + last))
            } else b.setContentText("Konuşma açık")
            return b.build()
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            (application as SariApp).voice.stop()
            stopSelf()
            return START_NOT_STICKY
        }
        val type = if (Build.VERSION.SDK_INT >= 30) ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE else 0
        try {
            ServiceCompat.startForeground(this, ID, build(this), type)
        } catch (e: Exception) {
            (application as SariApp).logger.log("canli", "Ön plan servisi başlatılamadı: ${e.message}")
            stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
