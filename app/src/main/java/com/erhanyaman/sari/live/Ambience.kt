package com.erhanyaman.sari.live

import android.media.AudioAttributes
import android.media.MediaPlayer
import com.erhanyaman.sari.R
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.command.TurkishText

/**
 * Karaktere ve anlatilan hikayeye gore hafif ortam sesi/muzigi.
 * Ayarlar > Ses'ten kapatilabilir; ses seviyesi dusuktur ve asistan konusurken biraz daha kisilir.
 */
class Ambience(private val app: SariApp) {
    private var player: MediaPlayer? = null
    private var current: Int = 0
    private var duck = false

    companion object {
        fun forChip(id: String): Int = when (id) {
            "falci" -> R.raw.amb_mistik
            "dede" -> R.raw.amb_ates
            "cocuk" -> R.raw.amb_oyun
            "deli" -> R.raw.amb_deli
            "sporcu" -> R.raw.amb_enerji
            "diyetisyen" -> R.raw.amb_orman
            "ogretmen", "teknoloji" -> R.raw.amb_odak
            "furkan" -> R.raw.amb_gece
            "fm" -> R.raw.amb_enerji
            else -> R.raw.amb_sakin
        }

        /** Hikayenin konusuna uygun ortam (null: degistirme). */
        fun forStory(text: String): Int? {
            val n = TurkishText.normalize(text)
            return when {
                listOf("deniz", "gemi", "balik", "ada", "korsan", "dalga").any { n.contains(it) } -> R.raw.amb_deniz
                listOf("yagmur", "firtina", "simsek").any { n.contains(it) } -> R.raw.amb_yagmur
                listOf("orman", "kurt", "agac", "kirmizi baslikli", "ayi", "tilki", "koy").any { n.contains(it) } -> R.raw.amb_orman
                listOf("gece", "korku", "hayalet", "karanlik", "yildiz", "ay isigi").any { n.contains(it) } -> R.raw.amb_gece
                listOf("peri", "sihir", "buyu", "cin", "masal").any { n.contains(it) } -> R.raw.amb_mistik
                else -> null
            }
        }
    }

    private val level: Float get() = app.settings.ambienceVolume * (if (duck) 0.45f else 1f)

    @Synchronized
    fun play(res: Int) {
        if (!app.settings.ambienceOn) { stop(); return }
        if (res == current && player != null) { player?.setVolume(level, level); return }
        stop()
        val mp = runCatching { MediaPlayer.create(app, res, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(), 0) }.getOrNull() ?: return
        mp.isLooping = true
        mp.setVolume(0f, 0f)
        mp.start()
        player = mp; current = res
        // yumusak giris
        Thread { for (i in 1..20) { Thread.sleep(60); val v = level * i / 20f; runCatching { if (player === mp) mp.setVolume(v, v) } } }.start()
    }

    fun playForChip(id: String) = play(forChip(id))

    /** Anlatim sirasinda konuya gore ortam degistir. */
    fun storyHint(text: String) { if (app.settings.ambienceOn && player != null) forStory(text)?.let { play(it) } }

    fun duck(on: Boolean) { duck = on; player?.setVolume(level, level) }

    fun refresh() { player?.setVolume(level, level); if (!app.settings.ambienceOn) stop() }

    @Synchronized
    fun stop() {
        player?.let { runCatching { it.stop() }; runCatching { it.release() } }
        player = null; current = 0
    }
}
