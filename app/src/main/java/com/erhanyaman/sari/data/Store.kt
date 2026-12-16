package com.erhanyaman.sari.data

import org.json.JSONArray
import org.json.JSONObject

/**
 * Premium paketleri ve destek WhatsApp numarasi. Yonetici uygulamasi GitHub'daki config.json'u gunceller;
 * dosya yoksa varsayilan paketler gosterilir. Satin alma, kullanicinin kendi WhatsApp'indan yoneticiye
 * yazmasiyla baslar; anahtar yonetici tarafindan uretilip gonderilir.
 */
object StoreConfig {
    data class Plan(val id: String, val name: String, val price: String, val desc: String)
    data class Config(val whatsapp: String, val waText: String, val plans: List<Plan>, val note: String, val pinTitle: String = DEFAULT_PIN_TITLE, val pinBody: String = DEFAULT_PIN_BODY)
    const val DEFAULT_PIN_TITLE = "🎁 3 ay sınırsız Premium hediye!"
    const val DEFAULT_PIN_BODY = "EROAİ hakkındaki görüşünü ve önerilerini birkaç cümleyle yaz, ekran görüntüleriyle birlikte WhatsApp'tan bize gönder; 3 aylık sınırsız Premium kodunu hediye edelim."

    val DEFAULT_PLANS = listOf(
        Plan("haftalik", "Haftalık Premium", "250 TL", "7 gün boyunca tüm Premium karakterler ve özellikler"),
        Plan("aylik", "Aylık Premium", "800 TL", "30 gün boyunca tüm Premium karakterler ve özellikler"),
        Plan("yillik", "Yıllık Premium", "8.000 TL", "365 gün boyunca tüm Premium karakterler ve özellikler"),
    )
    val DEFAULT = Config("", "Merhaba, EROAİ hakkında yazıyorum.", DEFAULT_PLANS, "")

    fun parse(json: String?): Config = runCatching {
        if (json.isNullOrBlank()) return DEFAULT
        val o = JSONObject(json)
        val arr = o.optJSONArray("plans")
        val plans = if (arr == null || arr.length() == 0) DEFAULT_PLANS else (0 until arr.length()).map { i ->
            val p = arr.getJSONObject(i)
            Plan(p.optString("id", "p$i"), p.optString("name"), p.optString("price"), p.optString("desc"))
        }.filter { it.name.isNotBlank() }
        val pin = o.optJSONObject("pinned")
        Config(digits(o.optString("whatsapp")), o.optString("waText").ifBlank { DEFAULT.waText }, plans, o.optString("note"),
            if (pin == null) DEFAULT_PIN_TITLE else pin.optString("title"), if (pin == null) DEFAULT_PIN_BODY else pin.optString("body"))
    }.getOrDefault(DEFAULT)

    fun toJson(c: Config): String = JSONObject().put("whatsapp", c.whatsapp).put("waText", c.waText).put("note", c.note)
        .put("plans", JSONArray().apply { c.plans.forEach { put(JSONObject().put("id", it.id).put("name", it.name).put("price", it.price).put("desc", it.desc)) } })
        .toString(2)

    /** "+90 (532) 000 00 00" -> "905320000000"; basinda 0 varsa Turkiye kodu eklenir. */
    fun digits(raw: String): String {
        val d = raw.filter { it.isDigit() }
        return when {
            d.isBlank() -> ""
            d.startsWith("00") -> d.drop(2)
            d.startsWith("0") && d.length == 11 -> "90" + d.drop(1)
            d.length == 10 && d.startsWith("5") -> "90$d"
            else -> d
        }
    }

    fun waLink(number: String, text: String): String = "https://wa.me/$number?text=" + java.net.URLEncoder.encode(text, "UTF-8").replace("+", "%20")

    fun buyText(p: Plan, deviceId: String) = "Merhaba, EROAİ ${p.name} (${p.price}) paketini satın almak istiyorum. Cihaz kimliğim: $deviceId"
}
