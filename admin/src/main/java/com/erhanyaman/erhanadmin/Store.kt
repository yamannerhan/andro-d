package com.erhanyaman.erhanadmin

import org.json.JSONArray
import org.json.JSONObject

/** EROAİ'deki "Premium Satın Al" sayfasi ve destek WhatsApp numarasi (config.json). */
object Store {
    data class Plan(val id: String, val name: String, val price: String, val desc: String)
    data class Config(val whatsapp: String, val waText: String, val plans: List<Plan>, val note: String, val pinTitle: String = PIN_T, val pinBody: String = PIN_B,
                      val season: String = "auto", val hats: Boolean = true, val seasonText: String = "",
                      val seasonColor: String = "#FFFFFF", val seasonSize: Int = 15)
    val SEASONS = listOf("auto" to "Otomatik (tarihe göre)", "kapali" to "Kapalı", "yilbasi" to "🎄 Yılbaşı", "kis" to "❄️ Kış", "ilkbahar" to "🌸 İlkbahar",
        "yaz" to "☀️ Yaz", "sonbahar" to "🍂 Sonbahar", "bayram" to "🌙 Bayram / Özel gün")
    const val PIN_T = "🎁 3 ay sınırsız Premium hediye!"
    const val PIN_B = "EROAİ hakkındaki görüşünü ve önerilerini birkaç cümleyle yaz, ekran görüntüleriyle birlikte WhatsApp'tan bize gönder; 3 aylık sınırsız Premium kodunu hediye edelim."

    val DEFAULT = Config("", "Merhaba, EROAİ hakkında yazıyorum.", listOf(
        Plan("haftalik", "Haftalık Premium", "250 TL", "7 gün boyunca tüm Premium karakterler ve özellikler"),
        Plan("aylik", "Aylık Premium", "800 TL", "30 gün boyunca tüm Premium karakterler ve özellikler"),
        Plan("yillik", "Yıllık Premium", "8.000 TL", "365 gün boyunca tüm Premium karakterler ve özellikler"),
    ), "")

    fun parse(text: String): Config = runCatching {
        if (text.isBlank()) return DEFAULT
        val o = JSONObject(text)
        val a = o.optJSONArray("plans") ?: JSONArray()
        val plans = (0 until a.length()).map { i -> a.getJSONObject(i).let { Plan(it.optString("id", "p$i"), it.optString("name"), it.optString("price"), it.optString("desc")) } }
        val pin = o.optJSONObject("pinned")
        Config(o.optString("whatsapp"), o.optString("waText").ifBlank { DEFAULT.waText }, plans.ifEmpty { DEFAULT.plans }, o.optString("note"),
            pin?.optString("title") ?: PIN_T, pin?.optString("body") ?: PIN_B,
            o.optJSONObject("season")?.optString("mode", "auto") ?: "auto", o.optJSONObject("season")?.optBoolean("hats", true) ?: true, o.optJSONObject("season")?.optString("text").orEmpty(),
            o.optJSONObject("season")?.optString("color")?.ifBlank { null } ?: "#FFFFFF", o.optJSONObject("season")?.optInt("size", 15) ?: 15)
    }.getOrDefault(DEFAULT)

    /** config.json'da bu panelin bilmedigi alanlari (acilis muzigi vb.) korur. */
    fun merge(old: String, new: String): String = runCatching {
        val o = if (old.isBlank()) JSONObject() else JSONObject(old)
        val n = JSONObject(new)
        n.keys().forEach { o.put(it, n.get(it)) }
        o.toString(2) + "\n"
    }.getOrDefault(new)

    // ---- Ozel gun acilis muzigi (config.json "opening") ----
    data class Occasion(val id: String, val name: String, val from: String, val to: String, val music: String, val on: Boolean = true)
    val OCCASIONS = listOf(
        Occasion("noel", "Noel", "", "", "builtin:noel", false),
        Occasion("yilbasi", "Yılbaşı", "", "", "builtin:yilbasi", true),
        Occasion("ramazan", "Ramazan Bayramı", "", "", "builtin:bayram", false),
        Occasion("kurban", "Kurban Bayramı", "", "", "builtin:bayram", false),
        Occasion("23nisan", "23 Nisan Ulusal Egemenlik ve Çocuk Bayramı", "", "", "builtin:cocuk", false),
        Occasion("19mayis", "19 Mayıs Gençlik ve Spor Bayramı", "", "", "builtin:milli", false),
        Occasion("30agustos", "30 Ağustos Zafer Bayramı", "", "", "builtin:milli", false),
        Occasion("29ekim", "29 Ekim Cumhuriyet Bayramı", "", "", "builtin:milli", false),
        Occasion("sevgililer", "Sevgililer Günü", "", "", "builtin:sevgi", false),
    )
    val BUILTIN_MUSIC = listOf("builtin:noel" to "Noel çanları", "builtin:yilbasi" to "Yılbaşı", "builtin:bayram" to "Bayram (davul-zil)",
        "builtin:milli" to "Milli bayram marşı", "builtin:cocuk" to "Çocuk bayramı", "builtin:sevgi" to "Sevgi melodisi")
    data class Opening(val on: Boolean, val items: List<Occasion>)
    fun parseOpening(text: String): Opening = runCatching {
        val o = JSONObject(text.ifBlank { "{}" }).optJSONObject("opening") ?: return Opening(true, OCCASIONS)
        val a = o.optJSONArray("items") ?: JSONArray()
        Opening(o.optBoolean("on", true), (0 until a.length()).map { a.getJSONObject(it) }.map {
            Occasion(it.optString("id"), it.optString("name"), it.optString("from"), it.optString("to"), it.optString("music", "builtin:bayram"), it.optBoolean("on", true)) })
    }.getOrDefault(Opening(true, OCCASIONS))
    fun openingJson(op: Opening): JSONObject = JSONObject().put("on", op.on).put("items", JSONArray().apply {
        op.items.filter { it.name.isNotBlank() }.forEach { put(JSONObject().put("id", it.id).put("name", it.name.trim()).put("from", it.from.trim()).put("to", it.to.trim()).put("music", it.music).put("on", it.on)) }
    })
    fun validDate(s: String) = Regex("^(\\d{4}-)?\\d{2}-\\d{2}$").matches(s.trim())

    /** Numara: yalnizca rakamlar, ulke koduyla (0532… -> 90532…). Bos = WhatsApp dugmesi gizlenir. */
    fun cleanNumber(raw: String): String {
        val d = raw.filter { it.isDigit() }
        return when {
            d.isBlank() -> ""
            d.startsWith("00") -> d.drop(2)
            d.startsWith("0") && d.length == 11 -> "90" + d.drop(1)
            d.length == 10 && d.startsWith("5") -> "90$d"
            else -> d
        }
    }

    fun toJson(c: Config): String = JSONObject().put("whatsapp", cleanNumber(c.whatsapp)).put("waText", c.waText).put("note", c.note)
        .put("pinned", JSONObject().put("title", c.pinTitle.trim()).put("body", c.pinBody.trim()))
        .put("season", JSONObject().put("mode", c.season).put("hats", c.hats).put("text", c.seasonText.trim()).put("color", c.seasonColor).put("size", c.seasonSize))
        .put("plans", JSONArray().apply {
            c.plans.filter { it.name.isNotBlank() }.forEachIndexed { i, p ->
                put(JSONObject().put("id", p.id.ifBlank { "p$i" }).put("name", p.name.trim()).put("price", p.price.trim()).put("desc", p.desc.trim()))
            }
        }).toString(2) + "\n"
}


/** wallet.json: {"devices": {"<CIHAZ>": {"granted": 500}}} — uygulama bakiyeyi granted - harcanan olarak hesaplar. */
object Wallets {
    fun parse(text: String): Map<String, Int> = runCatching {
        val d = JSONObject(text.ifBlank { "{}" }).optJSONObject("devices") ?: return emptyMap()
        d.keys().asSequence().associate { it.uppercase() to (d.optJSONObject(it)?.optInt("granted") ?: 0) }
    }.getOrDefault(emptyMap())
    fun add(text: String, device: String, delta: Int): String {
        val o = runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrDefault(JSONObject())
        val d = o.optJSONObject("devices") ?: JSONObject().also { o.put("devices", it) }
        val key = d.keys().asSequence().firstOrNull { it.equals(device, true) } ?: device.uppercase()
        val e = d.optJSONObject(key) ?: JSONObject()
        e.put("granted", (e.optInt("granted") + delta).coerceAtLeast(0)).put("updated", System.currentTimeMillis())
        d.put(key, e)
        return o.toString(2) + "\n"
    }
}
