package com.erhanyaman.sari.live

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.erhanyaman.sari.R
import com.erhanyaman.sari.SariApp

/**
 * Uygulamanin icine gomulu kisa sesler: ERO FM acilis jingle'i, gol sesi, DELİ'nin muzik/komedi kliplari.
 * Calarken mikrofon sesi asistana gonderilmez (kendi sesini duyup cevap vermesin).
 */
class Clips(private val app: SariApp) {
    data class Clip(val id: String, val res: Int, val label: String, val group: String)

    companion object {
        val ALL = listOf(
            Clip("radyo_acilis", R.raw.radyo_acilis, "ERO FM açılış", "sistem"),
            Clip("gol", R.raw.gool, "Gol sesi", "sistem"),
            Clip("deli_dj", R.raw.deli_dj, "DELİ FM DJ anonsu", "deli"),
            Clip("gulme", R.raw.deli_gulme, "DELİ kahkahası", "deli"),
            Clip("muzik1", R.raw.deli_muzik1, "Komik kısa müzik 1", "deli"),
            Clip("muzik2", R.raw.deli_muzik2, "Komik kısa müzik 2", "deli"),
            Clip("muzik3", R.raw.deli_muzik4, "O deli gacı (komik müzik)", "deli"),
            Clip("roman1", R.raw.deli_roman1, "Oynak roman havası 1", "deli"),
            Clip("roman2", R.raw.deli_roman2, "Oynak roman havası 2", "deli"),
            Clip("damar", R.raw.deli_damar, "Damar (kaç kadeh kırıldı)", "deli"),
            Clip("cay_yok", R.raw.ks_cay_yok, "Kemal Sunal: Çay yok", "deli"),
            Clip("iyi_yemissiniz", R.raw.ks_iyi_bok, "Kemal Sunal: iyi yemişsiniz", "deli"),
            Clip("limon_hiyar", R.raw.ks_limon, "Kemal Sunal: limon ye, öyleyse hıyar", "deli"),
            Clip("korkusuz", R.raw.ks_korkusuz, "Kemal Sunal: Korkusuz Korkak", "deli"),
            Clip("aglama", R.raw.deli_aglama, "Yapmacık ağlama", "deli"),
            Clip("korku", R.raw.deli_korku, "Korku müziği", "deli"),
            Clip("joker", R.raw.deli_joker, "Joker kahkahası", "deli"),
            Clip("teke", R.raw.deli_teke, "Teke düşürme akımı", "deli"),
            Clip("tezgah", R.raw.deli_tezgah, "Tezgah lan bu!", "deli"),
            Clip("zula", R.raw.deli_zula, "Giriş müziği (uzun)", "deli"),
            Clip("deli_giris", R.raw.deli_giris, "DELİ giriş müziği", "sistem"),
        )
        val DELI_IDS = ALL.filter { it.group == "deli" }.map { it.id }
        fun byId(id: String) = ALL.firstOrNull { it.id == id }
    }

    private var mp: MediaPlayer? = null
    /** Bu zamana kadar mikrofon sesi gonderilmez. */
    @Volatile var busyUntil = 0L
    val busy get() = System.currentTimeMillis() < busyUntil

    /** Klibi calar; bitince onDone. Bilinmeyen kimlikte false. */
    @Synchronized
    fun play(id: String, volume: Float = 1f, onDone: (() -> Unit)? = null): Boolean {
        val c = byId(id) ?: return false
        stop()
        val p = runCatching {
            MediaPlayer.create(app, c.res, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), 0)
        }.getOrNull() ?: return false
        p.setVolume(volume, volume)
        busyUntil = System.currentTimeMillis() + p.duration + 400
        p.setOnCompletionListener { synchronized(this) { if (mp === it) { mp = null; busyUntil = System.currentTimeMillis() + 250 } }; it.release(); onDone?.invoke() }
        p.start(); mp = p
        if (c.group == "deli") app.voice.effect.value = id to System.currentTimeMillis()
        return true
    }

    /** Yoneticinin yukledigi ozel sesi (dosya) calar. */
    @Synchronized
    fun playFile(f: java.io.File, onDone: (() -> Unit)? = null, volume: Float = 1f): Boolean {
        if (!f.exists()) return false
        stop()
        val p = runCatching {
            MediaPlayer().apply {
                setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                setDataSource(f.absolutePath); prepare()
            }
        }.getOrNull() ?: return false
        busyUntil = System.currentTimeMillis() + p.duration + 400
        p.setOnCompletionListener { synchronized(this) { if (mp === it) { mp = null; busyUntil = System.currentTimeMillis() + 250 } }; it.release(); onDone?.invoke() }
        p.setVolume(volume.coerceIn(0f, 1f), volume.coerceIn(0f, 1f))
        p.start(); mp = p
        app.voice.effect.value = "ozel" to System.currentTimeMillis()
        return true
    }

    @Synchronized
    fun stop() { mp?.let { runCatching { it.stop() }; runCatching { it.release() } }; mp = null; busyUntil = 0 }
}
