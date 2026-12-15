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
        return "Okunmamış ${l.size} mesaj (emojileri okuma):\n" + l.takeLast(15).joinToString("\n") { "${f.format(Date(it.time))} ${it.app} - ${Emoji.strip(it.sender)}: ${Emoji.strip(it.text).take(300).ifBlank { "(emoji)" }}" }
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
        val text = rows.joinToString("\n") { (num, name, t) ->
            val nm = name.ifBlank { nameOf(app, num) ?: "" }
            "${f.format(Date(t))} - " + (if (nm.isNotBlank()) nm else if (num.isNotBlank()) "rehberde kayıtlı olmayan numara $num" else "Gizli numara")
        }
        p.edit().putLong("missed_since", rows.last().third).putString("missed_last", text.lines().last()).apply()
        return "${rows.size} cevapsız arama:\n$text"
    }

    data class Call(val number: String, val name: String, val type: Int, val time: Long, val duration: Long) {
        val label: String get() = name.ifBlank { number.ifBlank { "Gizli numara" } }
        val typeText: String get() = when (type) {
            CallLog.Calls.MISSED_TYPE -> "cevapsız"; CallLog.Calls.INCOMING_TYPE -> "gelen"; CallLog.Calls.OUTGOING_TYPE -> "giden"
            CallLog.Calls.REJECTED_TYPE -> "reddedilen"; CallLog.Calls.BLOCKED_TYPE -> "engellenen"; else -> "arama"
        }
    }

    fun hasCallLog(ctx: Context) = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CALL_LOG) == PackageManager.PERMISSION_GRANTED

    /** Telefonun arama kaydi (en yeni basta). Rehberde adi yoksa numara gosterilir. */
    fun calls(ctx: Context, limit: Int = 100): List<Call> {
        if (!hasCallLog(ctx)) return emptyList()
        val out = ArrayList<Call>()
        runCatching {
            ctx.contentResolver.query(CallLog.Calls.CONTENT_URI, arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.CACHED_NAME, CallLog.Calls.TYPE, CallLog.Calls.DATE, CallLog.Calls.DURATION),
                null, null, "${CallLog.Calls.DATE} DESC")?.use { c ->
                while (c.moveToNext() && out.size < limit) {
                    val num = c.getString(0).orEmpty()
                    out += Call(num, c.getString(1).orEmpty().ifBlank { nameOf(ctx, num) ?: "" }, c.getInt(2), c.getLong(3), c.getLong(4))
                }
            }
        }
        return out
    }

    /** "Beni en son kim aradi?" sorusu icin. */
    fun recentCalls(app: SariApp, n: Int = 8): String {
        if (!hasCallLog(app)) return "Arama kaydını görebilmem için Ayarlar > İzinler > Arama kaydı izni verilmeli."
        val l = calls(app, n)
        if (l.isEmpty()) return "Arama kaydı boş."
        val f = SimpleDateFormat("d MMM HH:mm", Locale("tr"))
        val inc = l.firstOrNull { it.type != CallLog.Calls.OUTGOING_TYPE }
        return (inc?.let { "Seni en son arayan: ${it.label}" + (if (it.name.isBlank() && it.number.isNotBlank()) " (rehberde kayıtlı değil, numara: ${it.number})" else "") + ", ${f.format(Date(it.time))}, ${it.typeText}.\n" } ?: "") +
            "Son aramalar:\n" + l.joinToString("\n") { "${f.format(Date(it.time))} - ${it.label}${if (it.name.isBlank() && it.number.isNotBlank()) "" else ""} (${it.typeText})" }
    }

    /** Cevapsiz aramalari "goruldu" say (kullanici "tamam/anlasildi" dediginde). */
    fun acknowledgeMissed(ctx: Context) = prefs(ctx).edit().putLong("missed_since", System.currentTimeMillis()).apply()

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
        val spoken = Emoji.strip(text)
        if (title.isBlank() || text.isBlank() || Regex("^\\d+ (yeni )?mesaj|new messages", RegexOption.IGNORE_CASE).containsMatchIn(text)) return
        val app = application as SariApp
        val m = Incoming.Msg(appName, title, text, sbn.postTime, false)
        if (Incoming.add(this, m) && app.settings.announceMessages && app.voice.active) {
            Incoming.markSaid(this) { it.app == m.app && it.sender == m.sender && it.text == m.text }
            app.voice.sayNotice("$appName'dan ${Emoji.strip(m.sender)} mesaj attı: ${spoken.take(200).ifBlank { "(yalnızca emoji gönderdi)" }}")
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


/** Sesli okumada emojiler soylenmez. */
object Emoji {
    private val re = Regex("[\\x{1F000}-\\x{1FAFF}\\x{2600}-\\x{27BF}\\x{2B00}-\\x{2BFF}\\x{FE0F}\\x{200D}\\x{20E3}\\x{E0020}-\\x{E007F}\\x{1F1E6}-\\x{1F1FF}]")
    fun strip(s: String): String = s.replace(re, "").replace(Regex("[ \\t]{2,}"), " ").trim()
}
