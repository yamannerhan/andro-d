package com.erhanyaman.sari.automation

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.ai.GeminiClient
import com.erhanyaman.sari.memory.Automation
import com.erhanyaman.sari.util.Notifier
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * Otomasyonlar WorkManager ile calisir (Android arka plan kisitlamalarina uygun).
 * Not: Android 10+ arka plandan uygulama ACAMAZ; "uygulama ac" otomasyonu dokununca acan bir bildirim gosterir.
 */
object Automations {
    private fun name(id: Long) = "sari_auto_$id"

    fun schedule(ctx: Context, a: Automation) {
        val wm = WorkManager.getInstance(ctx)
        if (!a.enabled) { wm.cancelUniqueWork(name(a.id)); return }
        val data = Data.Builder().putLong("id", a.id).build()
        when (a.type) {
            "reminder" -> {
                val delay = (a.at - System.currentTimeMillis()).coerceAtLeast(0)
                wm.enqueueUniqueWork(name(a.id), ExistingWorkPolicy.REPLACE,
                    OneTimeWorkRequestBuilder<AutomationWorker>().setInitialDelay(delay, TimeUnit.MILLISECONDS).setInputData(data).build())
            }
            "battery" -> wm.enqueueUniquePeriodicWork(name(a.id), ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<AutomationWorker>(15, TimeUnit.MINUTES).setInputData(data).build())
            else -> wm.enqueueUniquePeriodicWork(name(a.id), ExistingPeriodicWorkPolicy.UPDATE,
                PeriodicWorkRequestBuilder<AutomationWorker>(24, TimeUnit.HOURS)
                    .setInitialDelay(delayUntil(a.hour, a.minute), TimeUnit.MILLISECONDS).setInputData(data).build())
        }
    }

    fun cancel(ctx: Context, id: Long) = WorkManager.getInstance(ctx).cancelUniqueWork(name(id))

    fun delayUntil(h: Int, m: Int): Long {
        val now = Calendar.getInstance()
        val t = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m); set(Calendar.SECOND, 0) }
        if (!t.after(now)) t.add(Calendar.DAY_OF_YEAR, 1)
        return t.timeInMillis - now.timeInMillis
    }
}

class AutomationWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as SariApp
        val id = inputData.getLong("id", -1)
        val a = app.db.dao().automation(id) ?: return Result.success()
        if (!a.enabled) return Result.success()
        val nid = (2000 + id).toInt()
        when (a.type) {
            "reminder" -> {
                Notifier.show(applicationContext, nid, "ERHAN AI hatırlatma", a.label)
                app.db.dao().updateAutomation(a.copy(enabled = false))
            }
            "battery" -> {
                val th = a.param.toIntOrNull() ?: 20
                val lvl = app.phone.batteryLevel()
                val key = "bat_warned_$id"
                val prefs = applicationContext.getSharedPreferences("sari_auto", Context.MODE_PRIVATE)
                if (lvl in 0..th) {
                    if (!prefs.getBoolean(key, false)) {
                        Notifier.show(applicationContext, nid, "Pil düşük", "Pil %$lvl seviyesine düştü (eşik %$th).")
                        prefs.edit().putBoolean(key, true).apply()
                    }
                } else if (lvl > th + 5) prefs.edit().putBoolean(key, false).apply()
            }
            "daily_weather" -> {
                val city = a.param.ifBlank { app.settings.city }.ifBlank { "Türkiye" }
                val text = try {
                    app.gemini.generate(
                        "Türkçe, en fazla 3 cümle. Yalnızca arama sonuçlarındaki güncel bilgiyi kullan; bulamazsan bulamadığını söyle.",
                        listOf(GeminiClient.Turn("user", "Bugün $city için hava durumu nedir?")), useSearch = true,
                    ).text
                } catch (e: Exception) {
                    "Hava durumu alınamadı: ${e.message}"
                }
                Notifier.show(applicationContext, nid, "Günaydın — $city hava durumu", text)
            }
            "open_app_daily" -> {
                val launch = applicationContext.packageManager.getLaunchIntentForPackage(a.param)
                Notifier.show(applicationContext, nid, "ERHAN AI", "${a.label}: açmak için dokunun.", launchIntent = launch)
            }
            "daily_reminder" -> Notifier.show(applicationContext, nid, "ERHAN AI hatırlatma", a.label)
        }
        return Result.success()
    }
}
