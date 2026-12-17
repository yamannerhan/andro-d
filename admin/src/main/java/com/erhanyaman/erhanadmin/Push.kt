package com.erhanyaman.erhanadmin

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/** Imzali anlik duyuru (kullanici uygulamasindaki PushCodec ile ayni bicim). */
object Push {
    const val TOPIC = "erhanai-7a33cefb09f5ce6b2806"
    private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

    fun canonical(o: JSONObject) = listOf("id", "time", "title", "body", "chip", "to").joinToString("\n") { o.opt(it)?.toString() ?: "" } +
        (o.optString("key").takeIf { it.isNotBlank() }?.let { "\nkey:$it" } ?: "")

    /** key: hedef cihazda otomatik etkinlestirilecek lisans (yalnizca 'to' dolu mesajlarda). */
    fun sign(seed: ByteArray, id: String, time: Long, title: String, body: String, chip: String, to: String, key: String = ""): String {
        val o = JSONObject().put("id", id).put("time", time).put("title", title).put("body", body).put("chip", chip).put("to", to)
        if (key.isNotBlank()) o.put("key", key)
        o.put("sig", Crypto.hex(Crypto.sign(seed, canonical(o).toByteArray(Charsets.UTF_8))))
        return o.toString()
    }

    fun publish(signed: String) {
        val req = Request.Builder().url("https://ntfy.sh/$TOPIC").header("User-Agent", "ERHAN-AI-Admin")
            .post(signed.toRequestBody("text/plain; charset=utf-8".toMediaType())).build()
        http.newCall(req).execute().use { if (!it.isSuccessful) throw IllegalStateException("Anlık gönderim başarısız (${it.code}). İnternet bağlantını kontrol et.") }
    }

    const val USAGE_TOPIC = "erhanai-act-5e1c0b7d93a2f4"
    data class Use(val kind: String, val id: String, val label: String, val device: String, val time: Long,
                   val brand: String = "", val model: String = "", val name: String = "", val android: String = "", val app: String = "", val premium: Boolean = false,
                   val elmas: Int = -1, val spent: Int = -1, val level: Int = -1) {
        fun toJson() = JSONObject().put("k", kind).put("i", id).put("l", label).put("d", device).put("t", time).put("b", brand).put("m", model).put("n", name).put("a", android).put("v", app).put("p", premium)
            .put("e", elmas).put("sp", spent).put("lv", level)
        companion object {
            fun fromJson(o: JSONObject) = Use(o.optString("k"), o.optString("i"), o.optString("l"), o.optString("d"), o.optLong("t"), o.optString("b"), o.optString("m"), o.optString("n"), o.optString("a"), o.optString("v"), o.optBoolean("p"),
                o.optInt("e", -1), o.optInt("sp", -1), o.optInt("lv", -1))
        }
    }

    /** Son 12 saatteki kullanim kayitlari (ntfy onbellegi). */
    fun fetchUsage(): List<Use> {
        val req = Request.Builder().url("https://ntfy.sh/$USAGE_TOPIC/json?poll=1&since=12h").header("User-Agent", "ERHAN-AI-Admin").build()
        return http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) return emptyList()
            r.body?.string().orEmpty().lines().mapNotNull { line ->
                runCatching {
                    val o = JSONObject(line); if (o.optString("event") != "message") return@runCatching null
                    val m = JSONObject(o.getString("message"))
                    Use(m.optString("kind"), m.optString("id"), m.optString("label"), m.optString("device"), m.optLong("time"),
                        m.optString("brand"), m.optString("model"), m.optString("name"), m.optString("android"), m.optString("app"), m.optBoolean("premium"),
                        m.optInt("elmas", -1), m.optInt("spent", -1), m.optInt("level", -1))
                }.getOrNull()
            }
        }
    }
}
