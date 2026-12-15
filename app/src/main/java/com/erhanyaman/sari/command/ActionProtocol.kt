package com.erhanyaman.sari.command

import org.json.JSONObject

/**
 * Gemini eylem protokolu: Gemini bir islem onerdiginde "ACTION:{json}" dondurur.
 * Bu sinif onerilen eylemi bilinen komutlara cevirir; bilinmeyen turleri reddeder.
 * Donen komut yine Assistant'in lisans/izin/onay hattindan gecer (Gemini dogrudan islem yapamaz).
 */
object ActionProtocol {
    fun extractJson(t: String): JSONObject? {
        val s = t.indexOf('{'); val e = t.lastIndexOf('}')
        return if (s >= 0 && e > s) runCatching { JSONObject(t.substring(s, e + 1)) }.getOrNull() else null
    }

    fun parse(text: String): Command? {
        val i = text.indexOf("ACTION:")
        if (i < 0) return null
        val o = extractJson(text.substring(i)) ?: return null
        val target = o.optString("target")
        return when (o.optString("type")) {
            "open_app" -> target.takeIf { it.isNotBlank() }?.let { Command.OpenApp(it) }
            "call" -> target.takeIf { it.isNotBlank() }?.let { Command.Call(it) }
            "send_message" -> Command.SendMessage(target, o.optString("message"))
            "research" -> Command.Research(o.optString("query").ifBlank { target }, o.optBoolean("product"))
            "play_store" -> Command.PlayStore(o.optString("query").ifBlank { target })
            "device_info" -> Command.DeviceInfo(o.optString("topic", "genel").ifBlank { "genel" })
            "open_settings" -> Command.OpenSettings(o.optString("page", "genel").ifBlank { "genel" })
            "read_screen" -> Command.ReadScreen
            "reminder" -> Command.Reminder(o.optInt("minutes", 10).coerceIn(1, 7 * 24 * 60), o.optString("message").ifBlank { "Hatırlatma" })
            "remember" -> o.optString("message").takeIf { it.isNotBlank() }?.let { Command.Remember(it) }
            "email_compose" -> Command.Email("yaz", target, o.optString("message"))
            "email_inbox" -> Command.Email("kontrol")
            else -> null
        }
    }
}
