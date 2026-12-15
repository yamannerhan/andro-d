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

    fun canonical(o: JSONObject) = listOf("id", "time", "title", "body", "chip", "to").joinToString("\n") { o.opt(it)?.toString() ?: "" }

    fun sign(seed: ByteArray, id: String, time: Long, title: String, body: String, chip: String, to: String): String {
        val o = JSONObject().put("id", id).put("time", time).put("title", title).put("body", body).put("chip", chip).put("to", to)
        o.put("sig", Crypto.hex(Crypto.sign(seed, canonical(o).toByteArray(Charsets.UTF_8))))
        return o.toString()
    }

    fun publish(signed: String) {
        val req = Request.Builder().url("https://ntfy.sh/$TOPIC").header("User-Agent", "ERHAN-AI-Admin")
            .post(signed.toRequestBody("text/plain; charset=utf-8".toMediaType())).build()
        http.newCall(req).execute().use { if (!it.isSuccessful) throw IllegalStateException("Anlık gönderim başarısız (${it.code}). İnternet bağlantını kontrol et.") }
    }
}
