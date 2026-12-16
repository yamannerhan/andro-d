package com.erhanyaman.erhanadmin

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** licenses.json, promos.json ve messages.json uzerindeki saf (test edilebilir) degisiklikler. */
object Registry {
    private fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    private fun obj(text: String) = runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrElse { JSONObject() }
    private fun pretty(o: JSONObject) = o.toString(2) + "\n"

    /** Masaustu bicimi korunur: {"keys":[{"id","plan","note","status","created"}]} + karta ozel ek alanlar. */
    fun addKey(text: String, id: String, plan: String, note: String, extra: Map<String, Any> = emptyMap()): String {
        val o = obj(text)
        val keys = o.optJSONArray("keys") ?: JSONArray().also { o.put("keys", it) }
        val e = JSONObject().put("id", id).put("plan", plan).put("note", note).put("status", "active").put("created", today())
        extra.forEach { (k, v) -> e.put(k, v) }
        keys.put(e)
        return pretty(o)
    }

    fun setStatus(text: String, id: String, status: String): String {
        val o = obj(text)
        val keys = o.optJSONArray("keys") ?: return pretty(o)
        for (i in 0 until keys.length()) keys.optJSONObject(i)?.let { if (it.optString("id") == id) it.put("status", status) }
        return pretty(o)
    }

    /** Kodu cihaza baglar; kayit yoksa (mobil anahtarla uretilmis) eklenir. Zaten bagliysa degistirmez. */
    fun bindDevice(text: String, id: String, device: String, owner: String, label: String): String {
        val o = obj(text)
        val keys = o.optJSONArray("keys") ?: JSONArray().also { o.put("keys", it) }
        for (i in 0 until keys.length()) keys.optJSONObject(i)?.let { k ->
            if (k.optString("id") == id) {
                if (k.optString("device").isNotBlank()) return text
                k.put("device", device.uppercase()); if (owner.isNotBlank()) k.put("owner", owner)
                return pretty(o)
            }
        }
        keys.put(JSONObject().put("id", id).put("plan", label).put("note", "Otomatik kayıt").put("status", "active").put("created", today())
            .put("device", device.uppercase()).apply { if (owner.isNotBlank()) put("owner", owner) })
        return pretty(o)
    }

    data class SoundRow(val id: String, val chip: String, val label: String, val file: String, val size: Long, val kind: String = "efekt", val mood: String = "")
    fun sounds(text: String): List<SoundRow> {
        val a = obj(text).optJSONArray("sounds") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.filter { it.optString("status", "active") == "active" }
            .map { SoundRow(it.optString("id"), it.optString("chip", "*"), it.optString("label"), it.optString("file"), it.optLong("size"), it.optString("kind", "efekt"), it.optString("mood")) }
    }
    fun addSound(text: String, id: String, chip: String, label: String, file: String, size: Long, kind: String = "efekt", mood: String = ""): String {
        val o = obj(text)
        val a = o.optJSONArray("sounds") ?: JSONArray().also { o.put("sounds", it) }
        // Karakterin tek giris sesi olur: yenisi eskisinin yerine gecer
        if (kind == "giris") for (i in a.length() - 1 downTo 0) a.optJSONObject(i)?.let { if (it.optString("chip") == chip && it.optString("kind") == "giris") a.remove(i) }
        a.put(JSONObject().put("id", id).put("chip", chip).put("label", label).put("file", file).put("size", size).put("kind", kind).put("mood", mood).put("status", "active").put("created", today()))
        return pretty(o)
    }
    fun removeSound(text: String, id: String): String {
        val o = obj(text)
        val a = o.optJSONArray("sounds") ?: return pretty(o)
        val keep = JSONArray(); for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (it.optString("id") != id) keep.put(it) }
        o.put("sounds", keep); return pretty(o)
    }

    /** "Serbest mod": acikken hic kimseden lisans anahtari istenmez (PC ve mobil ayni bu alani okur).
     * Kapaliyken herkesten anahtar istenir ve lisanssiz kullaniciya bu WhatsApp numarasina yonlendiren
     * bir dugme gosterilir. Masaustu Go panelindeki /api/mode_set ile AYNI "mode" alanini kullanir. */
    /** Bir platformun serbest modu: serbest acik ve until (ms) 0 ya da gelecekteyse lisans istenmez. */
    data class Side(val serbest: Boolean, val until: Long = 0L) {
        fun active(now: Long = System.currentTimeMillis()) = serbest && (until <= 0L || now < until)
    }
    data class Mode(val serbest: Boolean, val whatsapp: String, val pc: Side = Side(serbest), val android: Side = Side(false))

    fun mode(text: String): Mode {
        val m = obj(text).optJSONObject("mode") ?: return Mode(false, "")
        val legacy = m.optBoolean("serbest", false)
        fun side(name: String, def: Side) = m.optJSONObject(name)?.let { Side(it.optBoolean("serbest"), it.optLong("until")) } ?: def
        return Mode(legacy, m.optString("whatsapp", ""), side("pc", Side(legacy)), side("android", Side(false)))
    }

    /** PC ve Android serbest modunu AYRI AYRI yazar; eski PC surumleri icin "serbest" = PC ayari. Diger alanlar korunur. */
    fun setModes(text: String, pc: Side, android: Side, whatsapp: String): String {
        val o = obj(text)
        fun j(s: Side) = JSONObject().put("serbest", s.serbest).put("until", s.until)
        o.put("mode", JSONObject().put("serbest", pc.serbest).put("whatsapp", whatsapp.trim()).put("pc", j(pc)).put("android", j(android)))
        return pretty(o)
    }

    /** "keys" dizisine hic dokunmadan sadece "mode" alanini yazar/degistirir; diger tum alanlar korunur
     * (JSONObject read-modify-write olarak calistigi icin bilinmeyen alanlar da kaybolmaz). */
    fun setMode(text: String, serbest: Boolean, whatsapp: String): String {
        val o = obj(text)
        o.put("mode", JSONObject().put("serbest", serbest).put("whatsapp", whatsapp.trim()))
        return pretty(o)
    }

    data class KeyRow(val id: String, val plan: String, val note: String, val status: String, val created: String, val type: String, val chip: String, val device: String = "", val owner: String = "")

    fun keys(text: String): List<KeyRow> {
        val a = obj(text).optJSONArray("keys") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            KeyRow(it.optString("id"), it.optString("plan"), it.optString("note"), it.optString("status", "active"), it.optString("created"), it.optString("type", "serial"), it.optString("chip"), it.optString("device"), it.optString("owner"))
        }
    }

    /** Promosyon: kodun kendisi yazilmaz (ozet + sifreli anahtar). */
    fun addPromo(text: String, code: String, key: String, expires: String, note: String, label: String, salt: String = Crypto.newSalt()): String {
        val o = obj(text)
        val a = o.optJSONArray("promos") ?: JSONArray().also { o.put("promos", it) }
        a.put(JSONObject().put("h", Crypto.promoHash(code, salt)).put("salt", salt).put("data", Crypto.promoEncrypt(code, salt, key))
            .put("expires", expires).put("note", note).put("label", label).put("status", "active").put("created", today()))
        return pretty(o)
    }

    fun setPromoStatus(text: String, code: String, status: String): String {
        val o = obj(text)
        val a = o.optJSONArray("promos") ?: return pretty(o)
        for (i in 0 until a.length()) a.optJSONObject(i)?.let { if (Crypto.promoHash(code, it.optString("salt")) == it.optString("h")) it.put("status", status) }
        return pretty(o)
    }

    fun addMessage(text: String, id: String, title: String, body: String, chip: String, expires: Long, time: Long = System.currentTimeMillis(), to: String = ""): String {
        val o = obj(text)
        val old = o.optJSONArray("messages") ?: JSONArray()
        val a = JSONArray()
        a.put(JSONObject().put("id", id).put("title", title).put("body", body).put("time", time).put("chip", chip).put("expires", expires).apply { if (to.isNotBlank()) put("to", to) })
        for (i in 0 until minOf(old.length(), 49)) a.put(old.get(i))
        o.put("messages", a)
        return pretty(o)
    }

    fun removeMessage(text: String, id: String): String {
        val o = obj(text)
        val old = o.optJSONArray("messages") ?: return pretty(o)
        val a = JSONArray()
        for (i in 0 until old.length()) old.optJSONObject(i)?.let { if (it.optString("id") != id) a.put(it) }
        o.put("messages", a)
        return pretty(o)
    }

    fun messagesJson(rows: List<MsgRow>): String = pretty(JSONObject().put("messages", JSONArray().apply {
        rows.forEach { put(JSONObject().put("id", it.id).put("title", it.title).put("body", it.body).put("time", it.time).put("chip", it.chip).apply { if (it.to.isNotBlank()) put("to", it.to) }) }
    }))

    data class MsgRow(val id: String, val title: String, val body: String, val time: Long, val chip: String, val to: String = "")

    fun messages(text: String): List<MsgRow> {
        val a = obj(text).optJSONArray("messages") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map { MsgRow(it.optString("id"), it.optString("title"), it.optString("body"), it.optLong("time"), it.optString("chip"), it.optString("to")) }
    }

    data class CharRow(val id: String, val name: String, val title: String, val voice: String, val color: Long, val persona: String, val expertise: String,
                       val premium: Boolean, val exclusive: Boolean, val subtitle: String, val status: String = "active",
                       val locked: Boolean = false, val fon: Boolean? = null)

    fun characters(text: String): List<CharRow> {
        val a = obj(text).optJSONArray("characters") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            CharRow(it.optString("id"), it.optString("name"), it.optString("title"), it.optString("voice"), it.optLong("color"), it.optString("persona"),
                it.optString("expertise"), it.optBoolean("premium", true), it.optBoolean("exclusive"), it.optString("subtitle"), it.optString("status", "active"),
                it.optBoolean("locked"), if (it.has("fon")) it.optBoolean("fon") else null)
        }
    }

    fun putCharacter(text: String, c: CharRow): String {
        val o = obj(text)
        val old = o.optJSONArray("characters") ?: JSONArray()
        val a = JSONArray()
        for (i in 0 until old.length()) old.optJSONObject(i)?.let { if (it.optString("id") != c.id) a.put(it) }
        a.put(JSONObject().put("id", c.id).put("name", c.name).put("title", c.title).put("subtitle", c.subtitle).put("voice", c.voice).put("color", c.color)
            .put("persona", c.persona).put("expertise", c.expertise).put("premium", c.premium).put("exclusive", c.exclusive).put("locked", c.locked).put("status", "active")
            .apply { c.fon?.let { put("fon", it) } })
        o.put("characters", a)
        return pretty(o)
    }

    /** Hazir karakteri tum kullanicilarda gizler. */
    fun hideBuiltin(text: String, id: String): String {
        val o = obj(text)
        val old = o.optJSONArray("characters") ?: JSONArray()
        val a = JSONArray()
        for (i in 0 until old.length()) old.optJSONObject(i)?.let { if (it.optString("id") != id) a.put(it) }
        a.put(JSONObject().put("id", id).put("status", "removed"))
        o.put("characters", a)
        return pretty(o)
    }

    fun removeCharacter(text: String, id: String): String {
        val o = obj(text)
        val old = o.optJSONArray("characters") ?: return pretty(o)
        val a = JSONArray()
        for (i in 0 until old.length()) old.optJSONObject(i)?.let { if (it.optString("id") != id) a.put(it) }
        o.put("characters", a)
        return pretty(o)
    }

    /** Karakter adindan kimlik: turkce harfler sadelestirilir. */
    fun idOf(name: String): String = name.lowercase(java.util.Locale("tr")).map {
        when (it) { 'ç' -> 'c'; 'ğ' -> 'g'; 'ı' -> 'i'; 'ö' -> 'o'; 'ş' -> 's'; 'ü' -> 'u'; else -> it }
    }.filter { it.isLetterOrDigit() }.joinToString("").take(20).let { "y_$it" }
}
