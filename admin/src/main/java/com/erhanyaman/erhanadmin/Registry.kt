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
}
