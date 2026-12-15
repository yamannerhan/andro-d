package com.erhanyaman.sari.live

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin

/**
 * DELİ'nin ses efektleri: tamamen sentezlenir (dosya yok), 24 kHz 16-bit PCM.
 * Konusma oynaticisinin kuyruguna eklenir; boylece konusmayla CAKISMAZ ve onu kesmez.
 */
object DeliSfx {
    val KINDS = listOf("korna", "tren", "kahkaha", "aglama", "islik", "boing", "sasirma", "robot", "uzayli", "fren", "davul")
    private const val R = 24000
    private val cache = HashMap<String, ByteArray>()

    fun pcm(kind: String): ByteArray? {
        val k = KINDS.firstOrNull { it == kind.lowercase().trim() } ?: return null
        return synchronized(cache) { cache.getOrPut(k) { toBytes(synth(k)) } }
    }

    private fun toBytes(x: FloatArray): ByteArray {
        val b = ByteArray(x.size * 2)
        var peak = 0.01f; for (v in x) if (abs(v) > peak) peak = abs(v)
        val g = 0.8f / peak
        for (i in x.indices) {
            val v = (x[i] * g * 32767f).toInt().coerceIn(-32768, 32767)
            b[2 * i] = (v and 0xFF).toByte(); b[2 * i + 1] = (v shr 8).toByte()
        }
        return b
    }

    private val rnd = java.util.Random(11)
    private fun noise() = rnd.nextFloat() * 2f - 1f
    private fun env(t: Double, len: Double, a: Double = 0.01, r: Double = 0.08): Double =
        (t / a).coerceAtMost(1.0) * ((len - t) / r).coerceIn(0.0, 1.0)

    private fun synth(k: String): FloatArray {
        val len = when (k) { "korna" -> 0.9; "tren" -> 1.8; "kahkaha" -> 1.6; "aglama" -> 1.7; "islik" -> 1.1; "boing" -> 0.8; "sasirma" -> 0.6
            "robot" -> 1.2; "uzayli" -> 1.4; "fren" -> 1.1; else -> 1.0 }
        val n = (len * R).toInt()
        val out = FloatArray(n)
        var ph = 0.0; var ph2 = 0.0
        var lp = 0f
        for (i in 0 until n) {
            val t = i.toDouble() / R
            val e = env(t, len)
            var v = 0.0
            when (k) {
                "korna" -> { // iki tonlu kare dalga: DUUUT
                    val sq = { f: Double -> if (sin(2 * PI * f * t) > 0) 1.0 else -1.0 }
                    v = (sq(392.0) * 0.5 + sq(494.0) * 0.5) * e * (if (t < 0.12 || t > 0.22) 1.0 else 0.0)
                }
                "tren" -> { // cuf cuf + duduk
                    val beat = (t * 4.5) % 1.0
                    v = noise() * exp(-beat * 9) * 0.9
                    if (t > 1.0) v += sin(2 * PI * 587.0 * t) * 0.35 + sin(2 * PI * 698.0 * t) * 0.3
                    v *= e
                }
                "kahkaha" -> { // "ha-ha-ha" darbeleri, perde asagi iner
                    val rate = 7.0; val p = (t * rate) % 1.0
                    val f0 = 330.0 - 90.0 * t / len
                    ph += 2 * PI * f0 / R
                    val saw = (ph / (2 * PI)) % 1.0 * 2 - 1
                    v = (saw * 0.6 + noise() * 0.35) * (if (p < 0.55) sin(PI * p / 0.55) else 0.0) * e
                }
                "aglama" -> { // "uhuuu" titreyen, inen ses
                    val f = 420.0 - 120.0 * t / len + 25.0 * sin(2 * PI * 6.5 * t)
                    ph += 2 * PI * f / R
                    v = (sin(ph) * 0.8 + sin(2 * ph) * 0.2) * e * (0.6 + 0.4 * sin(2 * PI * 1.6 * t).coerceAtLeast(0.0))
                }
                "islik" -> { val f = 1500.0 + 700.0 * sin(PI * t / len); ph += 2 * PI * f / R; v = sin(ph) * e }
                "boing" -> { val f = 180.0 + 220.0 * exp(-t * 4) * (1 + sin(2 * PI * 9 * t)); ph += 2 * PI * f / R; v = sin(ph) * exp(-t * 3) }
                "sasirma" -> { val f = 300.0 + 1200.0 * (t / len) * (t / len); ph += 2 * PI * f / R; v = sin(ph) * e }
                "robot" -> { val step = (t * 8).toInt(); val f = listOf(220.0, 330.0, 262.0, 392.0, 196.0, 294.0, 440.0, 247.0, 349.0, 220.0)[step % 10]
                    ph += 2 * PI * f / R; v = (if (sin(ph) > 0) 0.7 else -0.7) * sin(2 * PI * 30 * t) * e }
                "uzayli" -> { val f = 700.0 + 400.0 * sin(2 * PI * 3 * t) + 200.0 * sin(2 * PI * 0.7 * t); ph += 2 * PI * f / R; ph2 += 2 * PI * (f * 1.5) / R
                    v = (sin(ph) * 0.7 + sin(ph2) * 0.3) * e }
                "fren" -> { val f = 1900.0 - 900.0 * t / len; ph += 2 * PI * f / R
                    lp = lp * 0.7f + noise() * 0.3f; v = (sin(ph) * 0.5 + lp * 0.8) * e }
                else -> { // davul: ba-dum-tss
                    fun kick(t0: Double, f: Double): Double { val d = t - t0; return if (d < 0) 0.0 else sin(2 * PI * f * d * (1 + exp(-d * 30))) * exp(-d * 10) }
                    val cym = t - 0.42
                    v = kick(0.0, 140.0) * 0.8 + kick(0.18, 110.0) * 0.9 + (if (cym > 0) noise() * exp(-cym * 4.5) * 0.45 else 0.0)
                }
            }
            out[i] = v.toFloat()
        }
        return out
    }
}
