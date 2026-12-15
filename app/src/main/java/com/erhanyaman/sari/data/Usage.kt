package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** Kod/anahtar kullanildiginda yoneticiye kisa bir kullanim kaydi gider (kisisel veri yok: anahtar kimligi + cihaz kimligi). */
object Usage {
    const val TOPIC = "erhanai-act-5e1c0b7d93a2f4"

    fun report(app: SariApp, kind: String, id: String, label: String) {
        val body = JSONObject().put("kind", kind).put("id", id).put("label", label).put("device", app.settings.installId).put("time", System.currentTimeMillis()).toString()
        Thread {
            runCatching {
                app.http.newCall(Request.Builder().url("${PushCodec.SERVER}/$TOPIC").post(body.toRequestBody("text/plain; charset=utf-8".toMediaType())).build()).execute().close()
            }
        }.start()
    }
}
