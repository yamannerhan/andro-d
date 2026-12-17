package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

/** Kod/anahtar kullanildiginda yoneticiye kisa bir kullanim kaydi gider (kisisel veri yok: anahtar kimligi + cihaz kimligi). */
object Usage {
    const val TOPIC = "erhanai-act-5e1c0b7d93a2f4"

    /** Gunde bir kez cihaz bilgisi (marka, model, Android, surum) yoneticiye: cihaza ozel bildirim ve lisans icin. Kisisel veri gonderilmez. */
    fun heartbeat(app: SariApp) {
        val day = System.currentTimeMillis() / 86_400_000L
        if (app.settings.raw.getLong("hb_day", -1) == day) return
        app.settings.raw.edit().putLong("hb_day", day).apply()
        report(app, "cihaz", "", "Uygulama açıldı")
    }

    fun report(app: SariApp, kind: String, id: String, label: String) {
        val body = JSONObject().put("kind", kind).put("id", id).put("label", label).put("device", app.settings.installId).put("time", System.currentTimeMillis())
            .put("brand", runCatching { app.phone.brand() }.getOrDefault(android.os.Build.MANUFACTURER)).put("model", android.os.Build.MODEL)
            .put("name", runCatching { app.phone.marketName() }.getOrDefault("")).put("android", android.os.Build.VERSION.RELEASE)
            .put("app", com.erhanyaman.sari.BuildConfig.VERSION_NAME).put("premium", app.license.isValid)
            .put("elmas", com.erhanyaman.sari.shop.Shop.wallet.value.balance).put("spent", com.erhanyaman.sari.shop.Shop.wallet.value.spent)
            .put("level", com.erhanyaman.sari.shop.Level.level).toString()
        Thread {
            runCatching {
                app.http.newCall(Request.Builder().url("${PushCodec.SERVER}/$TOPIC").post(body.toRequestBody("text/plain; charset=utf-8".toMediaType())).build()).execute().close()
            }
        }.start()
    }
}
