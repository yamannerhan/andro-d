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

    data class KeyRow(val id: String, val plan: String, val note: String, val status: String, val created: String, val type: String, val chip: String)

    fun keys(text: String): List<KeyRow> {
        val a = obj(text).optJSONArray("keys") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            KeyRow(it.optString("id"), it.optString("plan"), it.optString("note"), it.optString("status", "active"), it.optString("created"), it.optString("type", "serial"), it.optString("chip"))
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
                       val premium: Boolean, val exclusive: Boolean, val subtitle: String, val status: String = "active")

    fun characters(text: String): List<CharRow> {
        val a = obj(text).optJSONArray("characters") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it) }.map {
            CharRow(it.optString("id"), it.optString("name"), it.optString("title"), it.optString("voice"), it.optLong("color"), it.optString("persona"),
                it.optString("expertise"), it.optBoolean("premium", true), it.optBoolean("exclusive"), it.optString("subtitle"), it.optString("status", "active"))
        }
    }

    fun putCharacter(text: String, c: CharRow): String {
        val o = obj(text)
        val old = o.optJSONArray("characters") ?: JSONArray()
        val a = JSONArray()
        for (i in 0 until old.length()) old.optJSONObject(i)?.let { if (it.optString("id") != c.id) a.put(it) }
        a.put(JSONObject().put("id", c.id).put("name", c.name).put("title", c.title).put("subtitle", c.subtitle).put("voice", c.voice).put("color", c.color)
            .put("persona", c.persona).put("expertise", c.expertise).put("premium", c.premium).put("exclusive", c.exclusive).put("status", "active"))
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
