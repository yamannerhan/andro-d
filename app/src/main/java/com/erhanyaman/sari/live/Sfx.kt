package com.erhanyaman.sari.live

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.erhanyaman.sari.util.Settings
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/** Sentezlenmis kucuk ses efektleri (acilis, dusunme, onay, hata), cipe ozel ugultu ve hafif titresim. */
class Sfx(private val ctx: Context, private val settings: Settings) {
    private val rate = 22050
    private var humTrack: AudioTrack? = null
    private var thinkTrack: AudioTrack? = null

    private fun attrs() = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()

    private fun fmt() = AudioFormat.Builder().setSampleRate(rate).setEncoding(AudioFormat.ENCODING_PCM_16BIT)
        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()

    private fun tones(vararg notes: Pair<Double, Int>, decay: Double = 6.0): ShortArray {
        val total = notes.sumOf { it.second } * rate / 1000
        val out = ShortArray(total)
        var pos = 0
        for ((f, ms) in notes) {
            val n = ms * rate / 1000
            for (i in 0 until n) {
                val t = i.toDouble() / rate
                val env = exp(-decay * t) * minOf(1.0, i / (rate * 0.005))
                val v = (sin(2 * PI * f * t) * 0.6 + sin(2 * PI * f * 2 * t) * 0.15) * env
                if (pos + i < total) out[pos + i] = (v * 32767 * 0.8).toInt().toShort()
            }
            pos += n
        }
        return out
    }

    private fun playStatic(data: ShortArray, vol: Float, loop: Boolean = false): AudioTrack? = runCatching {
        val t = AudioTrack.Builder().setAudioAttributes(attrs()).setAudioFormat(fmt())
            .setBufferSizeInBytes(data.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
        t.write(data, 0, data.size)
        if (loop) t.setLoopPoints(0, data.size, -1)
        t.setVolume(vol)
        t.play()
        if (!loop) Thread { Thread.sleep((data.size * 1000L / rate) + 200); runCatching { t.release() } }.start()
        t
    }.getOrNull()

    private val vol: Float get() = settings.sfxVolume

    fun open(chip: Chip) { if (settings.sfxOn) playStatic(tones(base(chip) to 90, base(chip) * 1.5 to 90, base(chip) * 2 to 160), vol) }
    /**
     * Karakter gecis sesi; animasyonla ayni zaman cizelgesini kullanir:
     * 0-0.40 eski enerji sonumlenir (alcalan ugultu), 0.33-0.58 isik/parcacik pariltilari,
     * 0.52-0.82 yukselen sweep + goz acilis cini (0.62), 0.78-0.95 renk halkasi akoru.
     */
    fun transform(from: Chip, to: Chip, durationMs: Int) {
        if (!settings.sfxOn) return
        Thread {
            val n = durationMs * rate / 1000
            val out = ShortArray(n)
            val rnd = java.util.Random(7)
            val f0 = base(from) / 2; val f1 = base(to)
            var ph1 = 0.0; var ph2 = 0.0
            fun seg(v: Double, a: Double, b: Double) = ((v - a) / (b - a)).coerceIn(0.0, 1.0)
            val sparkles = List(18) { 0.33 + rnd.nextDouble() * 0.27 to (1800.0 + rnd.nextDouble() * 2600.0) }
            for (i in 0 until n) {
                val v = i.toDouble() / n; val t = i.toDouble() / rate
                var x = 0.0
                // 1) eski enerji: alcalan ugultu
                val d = seg(v, 0.0, 0.40)
                if (d < 1.0) { ph1 += 2 * PI * f0 * (1.0 - 0.45 * d) / rate; x += sin(ph1) * 0.35 * sin(PI * minOf(1.0, d * 1.6 + 0.05)) * (1 - d) }
                // 2) pariltilar
                for ((st, f) in sparkles) { val dt = t - st * durationMs / 1000.0; if (dt in 0.0..0.25) x += sin(2 * PI * f * dt) * exp(-22 * dt) * 0.12 }
                // 2b) patlama: alcak "bum" + parcalanma citirtisi (0.26)
                val tb = t - 0.26 * durationMs / 1000.0
                if (tb > 0 && tb < 1.2) {
                    x += sin(2 * PI * (48.0 + 70.0 * exp(-tb * 9)) * tb) * 0.75 * exp(-tb * 4.5) * minOf(1.0, tb * 300)
                    x += (rnd.nextDouble() * 2 - 1) * 0.55 * exp(-tb * 9) * (if (rnd.nextDouble() < 0.35) 1.0 else 0.35)
                }
                // 3) yukselen sweep
                val w = seg(v, 0.48, 0.66)
                if (w > 0 && w < 1) { ph2 += 2 * PI * (f1 * 0.5 + f1 * 1.2 * w * w) / rate; x += sin(ph2) * 0.22 * sin(PI * w) }
                // 3b) goz acilisi cini
                val te = t - 0.62 * durationMs / 1000.0
                if (te > 0) x += (sin(2 * PI * f1 * 2 * te) * 0.35 + sin(2 * PI * f1 * 3 * te) * 0.12) * exp(-5 * te)
                // 4) renk halkasi akoru
                val tr = t - 0.80 * durationMs / 1000.0
                if (tr > 0) x += (sin(2 * PI * f1 * tr) + sin(2 * PI * f1 * 1.25 * tr) * 0.8 + sin(2 * PI * f1 * 1.5 * tr) * 0.7) * 0.13 * exp(-3 * tr) * minOf(1.0, tr * 60)
                val fade = minOf(1.0, (n - i) / (rate * 0.05))
                out[i] = (x.coerceIn(-1.0, 1.0) * 32767 * 0.75 * fade).toInt().toShort()
            }
            playStatic(out, vol * settings.introVolume)
        }.start()
    }

    /** Acilis sesi: alcak guc yukselmesi + parilti + akor (yaklasik 2.4 sn). */
    fun intro() {
        if (!settings.sfxOn) return
        Thread {
            val n = 2400 * rate / 1000
            val out = ShortArray(n)
            var ph = 0.0
            for (i in 0 until n) {
                val t = i.toDouble() / rate
                var x = 0.0
                // guc yukselmesi (55 Hz -> 220 Hz)
                if (t < 1.1) { ph += 2 * PI * (55.0 + 165.0 * (t / 1.1) * (t / 1.1)) / rate; x += sin(ph) * 0.45 * (t / 1.1) * (1 - maxOf(0.0, (t - 0.9) / 0.2)) }
                // goz parlamasi "cin" (0.85 sn)
                val te = t - 0.85
                if (te > 0) x += (sin(2 * PI * 1318.5 * te) * 0.25 + sin(2 * PI * 1975.5 * te) * 0.12) * exp(-4.5 * te)
                // akor (1.05 sn): La minor -> guclu
                val ta = t - 1.05
                if (ta > 0) x += (sin(2 * PI * 220.0 * ta) + sin(2 * PI * 277.2 * ta) * 0.8 + sin(2 * PI * 329.6 * ta) * 0.7 + sin(2 * PI * 440.0 * ta) * 0.4) * 0.12 * exp(-1.4 * ta) * minOf(1.0, ta * 40)
                val fade = minOf(1.0, (n - i) / (rate * 0.08))
                out[i] = (x.coerceIn(-1.0, 1.0) * 32767 * 0.8 * fade).toInt().toShort()
            }
            playStatic(out, vol)
        }.start()
    }

    /** 24 kHz PCM16 (DELİ efektleri) calar. */
    fun playPcm24(pcm: ByteArray, mult: Float = 1f) {
        runCatching {
            val t = AudioTrack.Builder().setAudioAttributes(attrs())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(24000).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(pcm.size).setTransferMode(AudioTrack.MODE_STATIC).build()
            t.write(pcm, 0, pcm.size); t.setVolume((vol * mult).coerceIn(0f, 1f)); t.play()
            Thread { Thread.sleep(pcm.size / 48L + 300); runCatching { t.release() } }.start()
        }
    }

    fun confirm() { if (settings.sfxOn) playStatic(tones(1318.5 to 70, 1760.0 to 110), vol) }
    fun error() { if (settings.sfxOn) playStatic(tones(392.0 to 140, 261.6 to 220, decay = 3.0), vol) }
    fun close() { if (settings.sfxOn) playStatic(tones(880.0 to 80, 587.3 to 140), vol * 0.8f) }

    private fun base(chip: Chip) = when (chip.id) { "lina", "falci", "diyetisyen" -> 659.3; "dede", "avukat" -> 261.6; "cocuk" -> 880.0; else -> 440.0 }

    fun thinking(on: Boolean, chip: Chip) {
        if (!on || !settings.sfxOn || !settings.thinkingSound) { thinkTrack?.let { runCatching { it.stop(); it.release() } }; thinkTrack = null; return }
        if (thinkTrack != null) return
        val f = base(chip) * 2
        val len = rate * 9 / 10
        val d = ShortArray(len) { i ->
            val t = i.toDouble() / rate
            val env = if (t < 0.18) sin(PI * t / 0.18) else 0.0
            (sin(2 * PI * f * t) * env * 0.25 * 32767).toInt().toShort()
        }
        thinkTrack = playStatic(d, vol * 0.6f, loop = true)
    }

    fun hum(on: Boolean, chip: Chip) {
        if (!on || !settings.sfxOn || !settings.humOn) { humTrack?.let { runCatching { it.stop(); it.release() } }; humTrack = null; return }
        if (humTrack != null) return
        val f = base(chip) / 4
        val len = rate * 2
        // Tam periyotlu, kesintisiz dongu
        val cycles = (f * 2).toInt()
        val ff = cycles / 2.0
        val d = ShortArray(len) { i ->
            val t = i.toDouble() / rate
            ((sin(2 * PI * ff * t) * 0.5 + sin(2 * PI * ff * 2 * t) * 0.2 + sin(2 * PI * 0.5 * t) * 0.05) * 0.18 * 32767).toInt().toShort()
        }
        humTrack = playStatic(d, vol * 0.35f, loop = true)
    }

    fun stopAll() { thinking(false, ChipDefaults.ERHAN); hum(false, ChipDefaults.ERHAN) }

    fun tick() {
        if (!settings.haptics) return
        val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java).defaultVibrator
        else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            else v.vibrate(VibrationEffect.createOneShot(15, 60))
        }
    }
}
