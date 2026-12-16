package com.erhanyaman.sari.ui

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Her karakterin kendine ozel giris animasyonu (gecis efektinin ustune cizilir) ve sesi.
 * DEDE: ucusan kitaplar + sayfa sesi, FALCI: kristal kure + cin sesi, DOKTOR: EKG + bip, SPORCU: hiz cizgileri + duduk...
 */
object IntroFx {
    private const val RATE = 24000
    private val cache = HashMap<String, ByteArray>()

    /** Karakterin giris sesi (24 kHz PCM16), DELİ ve ERO FM icin null (kendi kliplerini calarlar). */
    fun pcm(chip: String): ByteArray? = synchronized(cache) { cache.getOrPut(chip) { synth(chip) ?: return null } }

    private fun synth(chip: String): ByteArray? {
        val rnd = java.util.Random(chip.hashCode().toLong())
        fun buf(sec: Double, f: (Double, Int) -> Double): ByteArray {
            val n = (sec * RATE).toInt(); val out = ByteArray(n * 2)
            for (i in 0 until n) {
                val v = (f(i.toDouble() / RATE, i).coerceIn(-1.0, 1.0) * 0.55 * 32767).toInt()
                out[2 * i] = (v and 0xFF).toByte(); out[2 * i + 1] = ((v shr 8) and 0xFF).toByte()
            }
            return out
        }
        fun tone(t: Double, f: Double) = sin(2 * PI * f * t)
        fun env(t: Double, a: Double, d: Double) = if (t < 0) 0.0 else (if (t < a) t / a else exp(-(t - a) / d))
        fun noise() = rnd.nextDouble() * 2 - 1
        var lp = 0.0
        return when (chip) {
            "dede" -> buf(2.2) { t, _ -> // sayfa hisirtilari + sicak akor
                val flips = listOf(0.05, 0.45, 0.8, 1.1, 1.35).sumOf { s -> val e = env(t - s, 0.01, 0.08); e * noise() * 0.7 }
                lp += (flips - lp) * 0.35
                lp + 0.25 * env(t - 0.2, 0.3, 0.9) * (tone(t, 196.0) + 0.6 * tone(t, 246.9) + 0.5 * tone(t, 293.7)) / 2
            }
            "falci" -> buf(2.4) { t, _ -> // mistik cin sesleri + derin ugultu
                val chimes = listOf(0.0 to 1318.5, 0.25 to 1567.98, 0.5 to 1975.5, 0.8 to 2349.3, 1.1 to 1760.0).sumOf { (s, f) -> env(t - s, 0.005, 0.5) * tone(t, f) * 0.35 }
                chimes + 0.3 * env(t, 0.6, 1.5) * tone(t, 110.0 + 3 * sin(t * 4))
            }
            "doktor" -> buf(1.8) { t, _ ->
                val beep = listOf(0.1, 0.6, 1.1).sumOf { s -> if (t in s..s + 0.12) tone(t, 1000.0) * 0.5 else 0.0 }
                val heart = listOf(0.35, 0.47, 0.85, 0.97, 1.35, 1.47).sumOf { s -> env(t - s, 0.005, 0.05) * tone(t, 55.0) }
                beep + heart
            }
            "sporcu" -> buf(1.4) { t, _ -> // duduk trili
                val trill = 1 + 0.06 * sin(2 * PI * 28 * t)
                (if (t < 0.9) env(t, 0.02, 3.0) * tone(t, 2600.0 * trill) * 0.5 else 0.0) + env(t - 0.95, 0.01, 0.15) * noise() * 0.3
            }
            "ogretmen" -> buf(2.0) { t, _ -> // okul zili
                env(t, 0.005, 0.7) * (tone(t, 880.0) + 0.5 * tone(t, 1760.0) + 0.3 * tone(t, 2640.0)) / 1.5 * (0.7 + 0.3 * sin(2 * PI * 16 * t))
            }
            "avukat" -> buf(1.6) { t, _ -> // tokmak vuruslari
                listOf(0.1, 0.45, 0.8).sumOf { s -> env(t - s, 0.002, 0.06) * (tone(t, 140.0) + 0.5 * noise()) }
            }
            "diyetisyen" -> buf(1.5) { t, _ -> // citir + ferah akor
                val crunch = listOf(0.05, 0.2, 0.35).sumOf { s -> env(t - s, 0.003, 0.03) * noise() }
                crunch * 0.6 + 0.3 * env(t - 0.5, 0.1, 0.6) * (tone(t, 523.3) + tone(t, 659.3) + tone(t, 784.0)) / 3
            }
            "cocuk" -> buf(1.6) { t, _ -> // yukselen "boing" + kikirdama
                val f = 220 + 700 * t
                env(t, 0.01, 0.5) * tone(t, f + 30 * sin(2 * PI * 9 * t)) * 0.6 + listOf(0.8, 0.95, 1.1, 1.25).sumOf { s -> env(t - s, 0.005, 0.05) * tone(t, 900.0) * 0.4 }
            }
            "teknoloji" -> buf(1.5) { t, _ -> // dijital arpej
                val notes = listOf(523.3, 659.3, 784.0, 1046.5, 1318.5, 1568.0)
                val k = (t / 0.12).toInt()
                if (k < notes.size) (if (sin(2 * PI * notes[k] * t) > 0) 0.35 else -0.35) * env(t - k * 0.12, 0.002, 0.08) else 0.0
            }
            "lina" -> buf(1.8) { t, _ -> // tatli arpej (akordeon tinisi)
                listOf(0.0 to 523.3, 0.15 to 659.3, 0.3 to 784.0, 0.45 to 1046.5).sumOf { (s, f) -> env(t - s, 0.02, 0.6) * (tone(t, f) + 0.4 * tone(t, f * 1.004)) * 0.35 }
            }
            "furkan" -> buf(1.8) { t, _ -> // kalp atisi + yumusak cin
                listOf(0.1, 0.25, 0.9, 1.05).sumOf { s -> env(t - s, 0.005, 0.07) * tone(t, 60.0) } + env(t - 0.4, 0.01, 0.8) * tone(t, 1046.5) * 0.25
            }
            "uzman" -> buf(1.6) { t, _ -> // tarama vizirtisi
                lp += (noise() - lp) * (0.02 + 0.3 * t / 1.6)
                lp * env(t, 0.6, 0.5) * 1.6 + 0.2 * env(t - 0.9, 0.01, 0.4) * tone(t, 880.0)
            }
            "deli", "fm" -> null
            else -> buf(1.4) { t, _ -> // enerji yukselisi
                env(t, 0.9, 0.3) * tone(t, 200 + 500 * t * t) * 0.5
            }
        }
    }

    /** Karaktere ozel cizim (v: 0..1 animasyon ilerlemesi). */
    fun draw(scope: DrawScope, chip: String, v: Float, color: Color, seeds: List<FloatArray>) { with(scope) {
        val w = size.width; val h = size.height; val c = Offset(w / 2, h * 0.45f)
        fun seg(a: Float, b: Float) = ((v - a) / (b - a)).coerceIn(0f, 1f)
        val fade = 1f - seg(0.85f, 1f)
        when (chip) {
            "dede" -> seeds.take(9).forEachIndexed { i, s ->
                val k = seg(0.05f + 0.05f * i, 0.55f + 0.04f * i)
                val start = Offset(if (i % 2 == 0) -w * 0.2f else w * 1.2f, h * s[1])
                val end = Offset(c.x + (s[0] - 0.5f) * w * 0.7f, c.y + (s[1] - 0.5f) * h * 0.35f)
                val p = Offset(start.x + (end.x - start.x) * k, start.y + (end.y - start.y) * k - sin(k * PI.toFloat()) * h * 0.12f)
                val bw = w * (0.1f + 0.05f * s[2]); val bh = bw * 0.72f
                rotate((1f - k) * 220f * (if (i % 2 == 0) 1 else -1), p) {
                    drawRoundRect(listOf(Color(0xFF8B4513), Color(0xFF7C2D12), Color(0xFF1E3A8A), Color(0xFF166534))[i % 4].copy(alpha = fade), Offset(p.x - bw / 2, p.y - bh / 2), Size(bw, bh), CornerRadius(4f))
                    val flap = sin(v * 40f + i) * 0.5f + 0.5f
                    drawRect(Color(0xFFFFF7E0).copy(alpha = fade), Offset(p.x - bw * 0.45f, p.y - bh * 0.42f), Size(bw * 0.43f, bh * 0.84f * (0.4f + 0.6f * flap)))
                    drawRect(Color(0xFFFFF7E0).copy(alpha = fade), Offset(p.x + bw * 0.02f, p.y - bh * 0.42f), Size(bw * 0.43f, bh * 0.84f))
                }
                drawCircle(Color(0xFFFDE68A).copy(alpha = 0.5f * fade * k), 3f + 4f * s[3], Offset(p.x + bw * 0.6f, p.y - bh * 0.6f))
            }
            "falci" -> {
                val rise = seg(0.0f, 0.5f); val r = w * 0.2f
                val bc = Offset(c.x, h * 1.1f + (c.y - h * 1.1f) * (1f - (1f - rise) * (1f - rise)))
                drawCircle(Brush.radialGradient(listOf(Color(0xFFE9D5FF).copy(alpha = 0.9f * fade), Color(0xFF7C3AED).copy(alpha = 0.7f * fade), Color(0xFF2E1065).copy(alpha = 0.9f * fade)), Offset(bc.x - r * 0.3f, bc.y - r * 0.3f), r * 1.4f), r, bc)
                for (k in 0 until 3) {
                    val a = v * 6f + k * 2.1f
                    drawCircle(Color.White.copy(alpha = 0.25f * fade), r * 0.35f, Offset(bc.x + cos(a) * r * 0.4f, bc.y + sin(a * 1.3f) * r * 0.3f))
                }
                drawCircle(Color(0xFFC084FC).copy(alpha = 0.6f * fade), r * (1.05f + 0.05f * sin(v * 20f)), bc, style = Stroke(4f))
                seeds.take(24).forEach { s -> val a = s[0] * 6.28f + v * 3f; val d = r * (1.3f + s[1]); drawCircle(Color(0xFFF0ABFC).copy(alpha = fade * (0.4f + 0.6f * abs(sin(v * 9f + s[2] * 6)))), 2f + 3f * s[3], Offset(bc.x + cos(a) * d, bc.y + sin(a) * d)) }
                drawRect(Color(0xFF4C1D95).copy(alpha = fade), Offset(bc.x - r * 0.6f, bc.y + r * 0.9f), Size(r * 1.2f, r * 0.25f))
            }
            "doktor" -> {
                val p = Path(); val y0 = h * 0.72f; val len = w * seg(0f, 0.8f)
                var x = 0f; p.moveTo(0f, y0)
                while (x < len) { val ph = (x / w * 3f) % 1f; val y = when { ph in 0.40f..0.44f -> y0 - h * 0.12f; ph in 0.44f..0.48f -> y0 + h * 0.06f; else -> y0 }; p.lineTo(x, y); x += 4f }
                drawPath(p, Color(0xFF22E36B).copy(alpha = fade), style = Stroke(5f))
                drawCircle(Color(0xFF22E36B).copy(alpha = fade), 8f, Offset(len, y0))
                val beat = 1f + 0.12f * abs(sin(v * 18f))
                drawCircle(Color(0xFFFF4D5E).copy(alpha = 0.25f * fade), w * 0.08f * beat, Offset(w * 0.85f, h * 0.15f))
            }
            "sporcu" -> {
                seeds.take(30).forEach { s -> val y = h * s[1]; val x = w * ((s[0] + v * (2f + s[2] * 3f)) % 1.3f) - w * 0.15f; drawLine(color.copy(alpha = 0.6f * fade), Offset(x, y), Offset(x - w * (0.1f + 0.2f * s[3]), y), strokeWidth = 3f) }
                drawArc(Color.White.copy(alpha = fade), -90f, 360f * seg(0f, 0.8f), false, Offset(c.x - w * 0.36f, c.y - w * 0.36f), Size(w * 0.72f, w * 0.72f), style = Stroke(6f))
            }
            "ogretmen" -> {
                val bw = w * 0.8f; val bh = h * 0.22f; val tl = Offset(c.x - bw / 2, h * 0.08f)
                drawRoundRect(Color(0xFF14532D).copy(alpha = 0.9f * fade), tl, Size(bw, bh), CornerRadius(12f))
                drawRoundRect(Color(0xFF92400E).copy(alpha = fade), tl, Size(bw, bh), CornerRadius(12f), style = Stroke(10f))
                val k = seg(0.1f, 0.7f)
                for (i in 0 until 3) { val lx = tl.x + bw * (0.12f + 0.28f * i); val prog = ((k * 3f) - i).coerceIn(0f, 1f); if (prog > 0f) drawLine(Color.White.copy(alpha = fade), Offset(lx, tl.y + bh * 0.75f), Offset(lx + bw * 0.18f * prog, tl.y + bh * (0.75f - 0.5f * prog)), strokeWidth = 6f) }
            }
            "avukat" -> {
                val sw = sin(v * 12f) * 12f * (1f - v)
                rotate(sw, Offset(c.x, h * 0.18f)) {
                    drawLine(Color(0xFFFBBF24).copy(alpha = fade), Offset(c.x - w * 0.3f, h * 0.18f), Offset(c.x + w * 0.3f, h * 0.18f), strokeWidth = 6f)
                    for (sx in listOf(-0.3f, 0.3f)) { drawLine(Color(0xFFFBBF24).copy(alpha = fade), Offset(c.x + w * sx, h * 0.18f), Offset(c.x + w * sx, h * 0.26f), strokeWidth = 3f); drawArc(Color(0xFFFBBF24).copy(alpha = fade), 0f, 180f, true, Offset(c.x + w * sx - w * 0.08f, h * 0.22f), Size(w * 0.16f, w * 0.1f)) }
                }
                drawLine(Color(0xFFFBBF24).copy(alpha = fade), Offset(c.x, h * 0.12f), Offset(c.x, h * 0.32f), strokeWidth = 7f)
            }
            "diyetisyen" -> seeds.take(26).forEachIndexed { i, s ->
                val y = -h * 0.1f + (h * 1.2f) * ((v * (0.8f + s[2]) + s[1]) % 1f); val x = w * s[0] + sin(v * 8f + i) * 20f
                if (i % 3 == 0) drawCircle(listOf(Color(0xFFEF4444), Color(0xFFF59E0B), Color(0xFF84CC16))[i % 3].copy(alpha = fade), 10f + 10f * s[3], Offset(x, y))
                else rotate(v * 300f + i * 40f, Offset(x, y)) { drawOval(Color(0xFF22C55E).copy(alpha = fade), Offset(x - 14f, y - 7f), Size(28f, 14f)) }
            }
            "cocuk" -> seeds.take(14).forEachIndexed { i, s ->
                val y = h * 1.1f - h * 1.3f * ((v * (0.7f + 0.5f * s[2]) + s[1] * 0.3f) % 1.2f); val x = w * s[0] + sin(v * 6f + i) * 24f
                val col = listOf(Color(0xFFEF4444), Color(0xFF3B82F6), Color(0xFFF59E0B), Color(0xFF22C55E), Color(0xFFEC4899))[i % 5].copy(alpha = fade)
                drawOval(col, Offset(x - 22f, y - 28f), Size(44f, 56f)); drawLine(Color.White.copy(alpha = 0.6f * fade), Offset(x, y + 28f), Offset(x + sin(v * 10f + i) * 8f, y + 80f), strokeWidth = 2f)
            }
            "teknoloji" -> for (i in 0 until 16) {
                val a = i * PI.toFloat() / 8f; val k = seg(0f, 0.7f); val r1 = w * 0.15f; val r2 = w * (0.15f + 0.45f * k)
                val p0 = Offset(c.x + cos(a) * r1, c.y + sin(a) * r1); val mid = Offset(c.x + cos(a) * r2, c.y + sin(a) * r2)
                drawLine(Color(0xFF22D3EE).copy(alpha = fade), p0, mid, strokeWidth = 3f)
                drawLine(Color(0xFF22D3EE).copy(alpha = fade), mid, Offset(mid.x + (if (i % 2 == 0) 30f else -30f) * k, mid.y), strokeWidth = 3f)
                drawCircle(Color(0xFF67E8F9).copy(alpha = fade), 5f, mid)
            }
            "lina", "furkan" -> seeds.take(18).forEachIndexed { i, s ->
                val y = h * 1.05f - h * 1.2f * ((v * (0.6f + 0.6f * s[2]) + s[1] * 0.4f) % 1.2f); val x = w * s[0] + sin(v * 5f + i) * 30f
                val sz = 16f + 18f * s[3]; val col = (if (chip == "lina") Color(0xFFC084FC) else Color(0xFFFF4D6D)).copy(alpha = fade)
                val p = Path().apply { moveTo(x, y + sz * 0.9f); cubicTo(x - sz * 1.4f, y - sz * 0.2f, x - sz * 0.5f, y - sz * 1.1f, x, y - sz * 0.35f); cubicTo(x + sz * 0.5f, y - sz * 1.1f, x + sz * 1.4f, y - sz * 0.2f, x, y + sz * 0.9f); close() }
                drawPath(p, col)
            }
            "uzman" -> for (k in 0 until 4) {
                val f = (v * 1.6f + k * 0.25f) % 1f
                drawCircle(color.copy(alpha = (1f - f) * 0.7f * fade), w * (0.1f + 0.5f * f), c, style = Stroke(3f))
                drawLine(color.copy(alpha = 0.5f * fade), Offset(0f, h * f), Offset(w, h * f), strokeWidth = 2f)
            }
            else -> Unit
        }
        Unit
    } }
}
