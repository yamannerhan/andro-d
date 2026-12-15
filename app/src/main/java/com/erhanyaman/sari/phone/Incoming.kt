package com.erhanyaman.sari.phone

import android.Manifest
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.CallLog
import android.provider.ContactsContract
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.erhanyaman.sari.SariApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Gelen mesajlar (bildirimlerden) ve cevapsiz aramalar. Soylenenler isaretlenir ve bir daha soylenmez;
 * en son kalinan yer hatirlanir.
 */
object Incoming {
    data class Msg(val app: String, val sender: String, val text: String, val time: Long, val said: Boolean)

    val MESSAGE_APPS = mapOf(
        "com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business", "org.telegram.messenger" to "Telegram",
        "com.instagram.android" to "Instagram", "com.facebook.orca" to "Messenger", "com.google.android.apps.messaging" to "Mesajlar",
        "com.samsung.android.messaging" to "Mesajlar", "com.android.mms" to "Mesajlar", "com.miui.mms" to "Mesajlar", "com.discord" to "Discord",
    )

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("erhan_incoming", Context.MODE_PRIVATE)

    fun load(ctx: Context): List<Msg> = runCatching {
        val a = JSONArray(prefs(ctx).getString("msgs", "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Msg(it.getString("a"), it.getString("s"), it.getString("t"), it.getLong("ts"), it.optBoolean("d")) }
    }.getOrDefault(emptyList())

    private fun save(ctx: Context, l: List<Msg>) = prefs(ctx).edit().putString("msgs", JSONArray().apply {
        l.takeLast(150).forEach { put(JSONObject().put("a", it.app).put("s", it.sender).put("t", it.text).put("ts", it.time).put("d", it.said)) }
    }.toString()).apply()

    /** Yeni mesaj eklenir (ayni gonderen + ayni metin tekrar eklenmez). Eklendiyse true. */
    @Synchronized
    fun add(ctx: Context, m: Msg): Boolean {
        val l = load(ctx)
        if (l.any { it.app == m.app && it.sender == m.sender && it.text == m.text }) return false
        save(ctx, l + m); return true
    }

    @Synchronized
    fun markSaid(ctx: Context, pred: (Msg) -> Boolean) = save(ctx, load(ctx).map { if (pred(it)) it.copy(said = true) else it })

    fun hasListenerAccess(ctx: Context): Boolean =
        android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners")?.contains(ctx.packageName) == true

    fun unreadMessages(app: SariApp): String {
        if (!hasListenerAccess(app)) return "Mesajları okuyabilmem için Ayarlar > İzinler > Bildirim erişimi açılmalı."
        val l = load(app).filter { !it.said }
        if (l.isEmpty()) {
            val last = load(app).lastOrNull()
            return "Yeni okunmamış mesaj yok." + (last?.let { " En son ${it.sender} (${it.app}) mesajında kalmıştık." } ?: "")
        }
        val f = SimpleDateFormat("HH:mm", Locale("tr"))
        markSaid(app) { !it.said }
        return "Okunmamış ${l.size} mesaj:\n" + l.takeLast(15).joinToString("\n") { "${f.format(Date(it.time))} ${it.app} - ${it.sender}: ${it.text.take(300)}" }
    }

    fun missedCalls(app: SariApp): String {
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.READ_CALL_LOG) != PackageManager.PERMISSION_GRANTED)
            return "Cevapsız aramaları görebilmem için Ayarlar > İzinler > Arama kaydı izni verilmeli."
        val p = prefs(app)
        val since = p.getLong("missed_since", System.currentTimeMillis() - 7 * 86_400_000L)
        val rows = ArrayList<Triple<String, String, Long>>()
        runCatching {
            app.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.DATE),
                "${CallLog.Calls.TYPE} = ? AND ${CallLog.Calls.DATE} > ?", arrayOf(CallLog.Calls.MISSED_TYPE.toString(), since.toString()), "${CallLog.Calls.DATE} ASC")?.use { c ->
                while (c.moveToNext()) rows += Triple(c.getString(0).orEmpty(), c.getString(1).orEmpty(), c.getLong(2))
            }
        }
        if (rows.isEmpty()) {
            val last = p.getString("missed_last", null)
            return "Yeni cevapsız arama yok." + (last?.let { " En son söylediğim: $it." } ?: "")
        }
        val f = SimpleDateFormat("d MMM HH:mm", Locale("tr"))
        val text = rows.joinToString("\n") { (num, name, t) -> "${f.format(Date(t))} - ${name.ifBlank { nameOf(app, num) ?: num.ifBlank { "Gizli numara" } }}" }
        p.edit().putLong("missed_since", rows.last().third).putString("missed_last", text.lines().last()).apply()
        return "${rows.size} cevapsız arama:\n$text"
    }

    fun nameOf(ctx: Context, number: String): String? {
        if (number.isBlank() || ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
        return runCatching {
            ctx.contentResolver.query(android.net.Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, android.net.Uri.encode(number)),
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
        }.getOrNull()
    }

    fun listenerComponent(ctx: Context) = ComponentName(ctx, MessageListener::class.java)
}

/** Gelen mesaj bildirimlerini yakalar (WhatsApp, SMS, Telegram...). Icerik yalnizca cihazda tutulur. */
class MessageListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val appName = Incoming.MESSAGE_APPS[sbn.packageName] ?: run {
            if (sbn.notification.category != android.app.Notification.CATEGORY_MESSAGE || sbn.packageName == packageName) return
            runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString() }.getOrDefault(sbn.packageName)
        }
        val n = sbn.notification
        if (n.flags and android.app.Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = n.extras
        val title = ex.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = (ex.getCharSequence(android.app.Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(android.app.Notification.EXTRA_TEXT))?.toString()?.trim().orEmpty()
        if (title.isBlank() || text.isBlank() || Regex("^\\d+ (yeni )?mesaj|new messages", RegexOption.IGNORE_CASE).containsMatchIn(text)) return
        val app = application as SariApp
        val m = Incoming.Msg(appName, title, text, sbn.postTime, false)
        if (Incoming.add(this, m) && app.settings.announceMessages && app.voice.active) {
            Incoming.markSaid(this) { it.app == m.app && it.sender == m.sender && it.text == m.text }
            app.voice.sayNotice("$appName'dan ${m.sender} mesaj attı: ${m.text.take(200)}")
        }
    }
}

/** Telefon durumu: aramada sesli asistan duraklar; istenirse gelen arama otomatik yanitlanir; cevapsiz arama soylenir. */
class CallStateReceiver : BroadcastReceiver() {
    companion object { @Volatile private var lastState = TelephonyManager.EXTRA_STATE_IDLE; @Volatile private var answered = false; @Volatile private var resume = false }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        val app = ctx.applicationContext as SariApp
        val st = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        when (st) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                answered = false
                if (app.voice.active) { resume = true; app.voice.stop(sound = false) }
                if (app.settings.autoAnswer && ContextCompat.checkSelfPermission(ctx, Manifest.permission.ANSWER_PHONE_CALLS) == PackageManager.PERMISSION_GRANTED) {
                    app.scope.launch {
                        delay(app.settings.autoAnswerSeconds * 1000L)
                        if (lastState == TelephonyManager.EXTRA_STATE_RINGING) runCatching {
                            @Suppress("DEPRECATION", "MissingPermission")
                            (ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager).acceptRingingCall()
                        }
                    }
                }
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> { answered = true; if (app.voice.active) { resume = true; app.voice.stop(sound = false) } }
            TelephonyManager.EXTRA_STATE_IDLE -> {
                val missed = lastState == TelephonyManager.EXTRA_STATE_RINGING && !answered
                if (resume) {
                    resume = false
                    app.scope.launch {
                        delay(1200)
                        if (app.inForeground || app.settings.backgroundListen) {
                            app.voice.start()
                            if (missed) { delay(4000); app.voice.sayNotice(Incoming.missedCalls(app)) }
                        }
                    }
                }
            }
        }
        lastState = st
    }
}
