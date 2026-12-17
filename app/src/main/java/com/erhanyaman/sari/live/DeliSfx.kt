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
    val KINDS = listOf("korna", "tren", "kahkaha", "aglama", "islik", "boing", "sasirma", "robot", "uzayli", "fren", "davul",
        "kikirdama", "kayak", "korku", "ciglik", "kosma", "oturma", "gegirme", "alkis", "horlama", "oksuruk", "kapi", "zil", "patlama", "sihir", "radyo", "osurma")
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
            "robot" -> 1.2; "uzayli" -> 1.4; "fren" -> 1.1; "kikirdama" -> 1.2; "kayak" -> 1.0; "korku" -> 2.0; "ciglik" -> 1.1; "kosma" -> 1.6
            "oturma" -> 0.7; "gegirme" -> 0.9; "alkis" -> 2.0; "horlama" -> 2.4; "oksuruk" -> 0.9; "kapi" -> 1.4; "zil" -> 1.2; "patlama" -> 1.4; "sihir" -> 1.2; "radyo" -> 1.6; "osurma" -> 1.1; else -> 1.0 }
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
                "kikirdama" -> { // hihihi: hizli, tiz kikirdama
                    val p = (t * 11) % 1.0; val f0 = 620.0 + 80 * sin(2 * PI * 3 * t); ph += 2 * PI * f0 / R
                    v = (sin(ph) * 0.7 + noise() * 0.2) * (if (p < 0.45) sin(PI * p / 0.45) else 0.0) * e
                }
                "kayak" -> { lp = lp * 0.85f + noise() * 0.15f; val sw = sin(PI * t / len); v = lp * 2.5 * sw * (1 + 0.5 * sin(2 * PI * 3 * t)) }
                "korku" -> { // gerilim: uyumsuz alcak akor + titreyen tiz ses
                    v = (sin(2 * PI * 55.0 * t) + sin(2 * PI * 58.3 * t) + sin(2 * PI * 82.4 * t) * 0.6) * 0.35 * e +
                        sin(2 * PI * (1250.0 + 60 * sin(2 * PI * 7 * t)) * t) * 0.18 * (t / len) * e
                }
                "ciglik" -> { val f = 900.0 + 500 * sin(PI * t / len) + 40 * sin(2 * PI * 9 * t); ph += 2 * PI * f / R
                    v = ((ph / (2 * PI)) % 1.0 * 2 - 1) * 0.6 * e + noise() * 0.25 * e }
                "kosma" -> { val p = (t * 6) % 1.0; lp = lp * 0.6f + noise() * 0.4f; v = (lp * 2 + sin(2 * PI * 90 * t) * 0.6) * exp(-p * 18) * e }
                "oturma" -> { val d = t - 0.05; v = if (d > 0) sin(2 * PI * 70 * d) * exp(-d * 9) + noise() * exp(-d * 25) * 0.5 else 0.0 }
                "gegirme" -> { val f = 95.0 - 25 * t / len + 12 * sin(2 * PI * 23 * t); ph += 2 * PI * f / R
                    v = ((ph / (2 * PI)) % 1.0 * 2 - 1) * (0.7 + 0.3 * noise()) * e }
                "osurma" -> { // titresimli, inen perdeli komik "pırt"
                    val f = 120.0 - 50 * t / len + 25 * sin(2 * PI * 31 * t) + 15 * sin(2 * PI * 7 * t); ph += 2 * PI * f / R
                    lp = lp * 0.7f + noise() * 0.3f
                    v = (((ph / (2 * PI)) % 1.0 * 2 - 1) * 0.6 + lp * 0.8) * (if (t < 0.03) t / 0.03 else 1.0) * (1 - t / len).coerceAtLeast(0.0) * e }
                "alkis" -> { var c = 0.0; for (j in 0 until 6) { val p = (t * (5.3 + j * 0.7) + j * 0.17) % 1.0; c += noise() * exp(-p * 40) }; v = c * 0.4 * e }
                "horlama" -> { val br = (t / 1.2) % 1.0; lp = lp * 0.8f + noise() * 0.2f
                    v = (lp * 3 + sin(2 * PI * 70 * t) * 0.4) * sin(PI * br).coerceAtLeast(0.0) * (if (br < 0.6) 1.0 else 0.2) * e }
                "oksuruk" -> { var c = 0.0; for (t0 in listOf(0.0, 0.3)) { val d = t - t0; if (d > 0) c += noise() * exp(-d * 14) + sin(2 * PI * 180 * d) * exp(-d * 18) * 0.5 }; v = c * e }
                "kapi" -> { val f = 420.0 + 300 * sin(2 * PI * 0.6 * t) + 40 * sin(2 * PI * 31 * t); ph += 2 * PI * f / R
                    v = ((ph / (2 * PI)) % 1.0 * 2 - 1) * 0.5 * e * (0.5 + 0.5 * sin(2 * PI * 17 * t)) }
                "zil" -> { v = (sin(2 * PI * 1320.0 * t) + sin(2 * PI * 1760.0 * t) * 0.6) * (if ((t * 12).toInt() % 2 == 0) 1.0 else 0.3) * e }
                "patlama" -> { lp = lp * 0.93f + noise() * 0.07f; v = (lp * 6 + sin(2 * PI * 45 * t) * exp(-t * 4)) * exp(-t * 3.5) }
                "sihir" -> { var c = 0.0; for (j in 0 until 6) { val d = t - j * 0.12; if (d > 0) c += sin(2 * PI * (1200.0 + j * 220) * d) * exp(-d * 8) }; v = c * 0.4 }
                "radyo" -> { // radyo jingle: tarama cizirtisi + uc notali anons
                    v = if (t < 0.5) { lp = lp * 0.5f + noise() * 0.5f; lp * 0.6 * (0.5 + 0.5 * sin(2 * PI * 40 * t)) }
                    else { val n2 = listOf(523.3, 659.3, 784.0, 1046.5); val idx = ((t - 0.5) / 0.25).toInt().coerceAtMost(3); val d = (t - 0.5) % 0.25
                        (sin(2 * PI * n2[idx] * t) + sin(2 * PI * n2[idx] * 2 * t) * 0.3) * exp(-d * 4) * e }
                }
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
