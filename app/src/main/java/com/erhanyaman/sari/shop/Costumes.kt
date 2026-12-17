package com.erhanyaman.sari.shop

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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/** Kostum, arka plan ve giris sesi cizim/sentezleri. t: 0..1 surekli donen zaman (animasyon). */
object Costumes {
    private val RGB = listOf(Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF00E5FF), Color(0xFF5856D6), Color(0xFFFF2D92), Color(0xFFFF3B30))

    /** Portrenin ustune kostum (portre kutusunun icine). */
    fun DrawScope.costume(look: String, t: Float, tint: Color) {
        val w = size.width; val h = size.height
        when (look) {
            "gozluk" -> {
                val y = h * 0.42f; val r = CornerRadius(w * 0.05f)
                drawRoundRect(Color(0xF0101010), Offset(w * 0.2f, y), Size(w * 0.26f, h * 0.13f), r)
                drawRoundRect(Color(0xF0101010), Offset(w * 0.54f, y), Size(w * 0.26f, h * 0.13f), r)
                drawRoundRect(Color(0xFF00E5FF), Offset(w * 0.2f, y), Size(w * 0.26f, h * 0.13f), r, style = Stroke(w * 0.012f))
                drawRoundRect(Color(0xFF00E5FF), Offset(w * 0.54f, y), Size(w * 0.26f, h * 0.13f), r, style = Stroke(w * 0.012f))
                drawLine(Color(0xFF00E5FF), Offset(w * 0.46f, y + h * 0.04f), Offset(w * 0.54f, y + h * 0.04f), w * 0.015f)
                drawLine(Color(0x66FFFFFF), Offset(w * 0.24f, y + h * 0.02f), Offset(w * 0.32f, y + h * 0.1f), w * 0.01f)
            }
            "kulaklik" -> {
                drawArc(Color(0xFF222831), 200f, 140f, false, Offset(w * 0.12f, h * 0.06f), Size(w * 0.76f, h * 0.7f), style = Stroke(w * 0.05f))
                val glow = Color.hsv((t * 360f) % 360f, 0.8f, 1f)
                listOf(w * 0.08f, w * 0.78f).forEach { x ->
                    drawRoundRect(Color(0xFF1B1F27), Offset(x, h * 0.36f), Size(w * 0.14f, h * 0.24f), CornerRadius(w * 0.05f))
                    drawRoundRect(glow, Offset(x, h * 0.36f), Size(w * 0.14f, h * 0.24f), CornerRadius(w * 0.05f), style = Stroke(w * 0.012f))
                }
            }
            "kovboy" -> {
                drawOval(Color(0xFF8B5A2B), Offset(w * 0.08f, h * 0.2f), Size(w * 0.84f, h * 0.14f))
                drawPath(Path().apply { moveTo(w * 0.28f, h * 0.26f); cubicTo(w * 0.28f, h * 0.0f, w * 0.72f, h * 0.0f, w * 0.72f, h * 0.26f); close() }, Color(0xFFA0692F))
                drawRect(Color(0xFF3E2723), Offset(w * 0.29f, h * 0.2f), Size(w * 0.42f, h * 0.04f))
            }
            "bere" -> {
                drawPath(Path().apply { moveTo(w * 0.18f, h * 0.3f); cubicTo(w * 0.2f, h * 0.02f, w * 0.8f, h * 0.02f, w * 0.82f, h * 0.3f); close() }, tint.copy(alpha = 0.95f))
                for (i in 0..6) drawLine(Color(0x33FFFFFF), Offset(w * (0.24f + i * 0.09f), h * 0.1f), Offset(w * (0.24f + i * 0.09f), h * 0.29f), w * 0.01f)
                drawRoundRect(Color.White, Offset(w * 0.15f, h * 0.26f), Size(w * 0.7f, h * 0.08f), CornerRadius(h * 0.04f))
                drawCircle(Color.White, w * 0.07f, Offset(w * 0.5f, h * 0.05f))
            }
            "korsan" -> {
                drawPath(Path().apply { moveTo(w * 0.1f, h * 0.3f); quadraticTo(w * 0.5f, -h * 0.08f, w * 0.9f, h * 0.3f); quadraticTo(w * 0.5f, h * 0.2f, w * 0.1f, h * 0.3f); close() }, Color(0xFF111111))
                drawCircle(Color.White, w * 0.05f, Offset(w * 0.5f, h * 0.17f))
                drawLine(Color.White, Offset(w * 0.43f, h * 0.24f), Offset(w * 0.57f, h * 0.28f), w * 0.015f)
                drawLine(Color.White, Offset(w * 0.57f, h * 0.24f), Offset(w * 0.43f, h * 0.28f), w * 0.015f)
                drawPath(Path().apply { moveTo(w * 0.1f, h * 0.3f); quadraticTo(w * 0.5f, h * 0.2f, w * 0.9f, h * 0.3f) }, Color(0xFFFFC107), style = Stroke(w * 0.012f))
            }
            "buyucu" -> {
                drawPath(Path().apply { moveTo(w * 0.2f, h * 0.32f); lineTo(w * 0.62f, -h * 0.02f); lineTo(w * 0.8f, h * 0.32f); close() }, Color(0xFF3A1C71))
                drawOval(Color(0xFF2A1458), Offset(w * 0.1f, h * 0.27f), Size(w * 0.8f, h * 0.1f))
                for (i in 0..4) { val a = (t * 6.28f + i) ; drawCircle(Color(0xFFFFD54F).copy(alpha = 0.6f + 0.4f * sin(a)), w * 0.018f, Offset(w * (0.38f + 0.07f * i), h * (0.25f - 0.04f * i))) }
            }
            "hale" -> {
                val a = 0.7f + 0.3f * sin(t * 6.28f * 2)
                drawOval(Color(0xFFFFD54F).copy(alpha = 0.35f * a), Offset(w * 0.18f, h * 0.0f), Size(w * 0.64f, h * 0.18f))
                drawOval(Color(0xFFFFE082).copy(alpha = a), Offset(w * 0.22f, h * 0.03f), Size(w * 0.56f, h * 0.12f), style = Stroke(w * 0.03f))
            }
            "tac" -> {
                val p = Path().apply {
                    moveTo(w * 0.22f, h * 0.3f); lineTo(w * 0.22f, h * 0.12f); lineTo(w * 0.34f, h * 0.2f); lineTo(w * 0.5f, h * 0.04f)
                    lineTo(w * 0.66f, h * 0.2f); lineTo(w * 0.78f, h * 0.12f); lineTo(w * 0.78f, h * 0.3f); close()
                }
                drawPath(p, Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFFFA000))))
                listOf(0.34f to Color(0xFFE53935), 0.5f to Color(0xFF1E88E5), 0.66f to Color(0xFF43A047)).forEach { (x, c) -> drawCircle(c, w * 0.03f, Offset(w * x, h * 0.25f)) }
                drawCircle(Color.White.copy(alpha = 0.5f + 0.5f * sin(t * 6.28f * 3)), w * 0.012f, Offset(w * 0.5f, h * 0.07f))
            }
            "boynuz" -> {
                listOf(1f, -1f).forEach { s ->
                    val x0 = w * (0.5f + s * 0.16f)
                    drawPath(Path().apply { moveTo(x0 - w * 0.05f, h * 0.24f); quadraticTo(x0 + s * w * 0.2f, h * 0.12f, x0 + s * w * 0.18f, -h * 0.02f); quadraticTo(x0 + s * w * 0.06f, h * 0.12f, x0 + w * 0.05f, h * 0.26f); close() }, Color(0xFF1A1A1A))
                    drawCircle(Color(0xFFFF5722).copy(alpha = 0.6f + 0.4f * sin(t * 6.28f * 4)), w * 0.02f, Offset(x0 + s * w * 0.17f, h * 0.0f))
                }
            }
            "ates" -> {
                for (i in 0 until 26) {
                    val a = i / 26f * 6.2832f
                    val flick = 0.06f + 0.05f * sin(t * 6.28f * 5 + i * 1.7f)
                    val c = Offset(w / 2 + cos(a) * w * 0.47f, h / 2 + sin(a) * h * 0.47f)
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFEB3B), Color(0xFFFF5722), Color.Transparent), c, w * (flick + 0.04f)), w * (flick + 0.04f), c)
                }
            }
            "galaksi" -> {
                for (i in 0 until 9) {
                    val a = (i / 9f + t) * 6.2832f
                    val c = Offset(w / 2 + cos(a) * w * 0.3f, h * 0.12f + sin(a) * h * 0.06f)
                    drawCircle(Color.hsv((i * 40f + t * 360f) % 360f, 0.5f, 1f), w * (0.018f + 0.01f * sin(a)), c)
                }
                drawOval(Color(0x553F51B5), Offset(w * 0.18f, h * 0.06f), Size(w * 0.64f, h * 0.12f))
            }
            "rgb" -> {
                rotate(t * 360f) { drawCircle(Brush.sweepGradient(RGB, center), w * 0.47f, center, style = Stroke(w * 0.05f)) }
                drawCircle(Color.White.copy(alpha = 0.25f), w * 0.47f, center, style = Stroke(w * 0.012f))
            }
        }
    }

    /** Portrenin arkasina arka plan (genis alan). */
    fun DrawScope.background(look: String, t: Float, tint: Color) {
        val w = size.width; val h = size.height
        val rnd = java.util.Random(look.hashCode().toLong())
        when (look) {
            "gece" -> { drawRect(Brush.verticalGradient(listOf(Color(0xFF020A2A), Color(0xFF0A2A6B)))); repeat(40) { drawCircle(Color.White.copy(alpha = 0.3f + 0.7f * rnd.nextFloat() * (0.5f + 0.5f * sin(t * 6.28f * 2 + it))), 2f, Offset(rnd.nextFloat() * w, rnd.nextFloat() * h * 0.8f)) } }
            "gunbatimi" -> { drawRect(Brush.verticalGradient(listOf(Color(0xFF2B1055), Color(0xFFD53369), Color(0xFFFFB347)))); drawCircle(Color(0xFFFFE082).copy(alpha = 0.8f), w * 0.18f, Offset(w * 0.5f, h * 0.85f)) }
            "okyanus" -> { drawRect(Brush.verticalGradient(listOf(Color(0xFF00334E), Color(0xFF005C97), Color(0xFF00A8CC))))
                for (k in 0..3) { val p = Path(); for (x in 0..40) { val xx = w * x / 40; val yy = h * (0.55f + k * 0.12f) + sin(xx / w * 12 + t * 6.28f + k) * 10; if (x == 0) p.moveTo(xx, yy) else p.lineTo(xx, yy) }; drawPath(p, Color.White.copy(alpha = 0.15f), style = Stroke(3f)) } }
            "aurora" -> { drawRect(Color(0xFF020B1A)); for (k in 0..2) { val p = Path(); p.moveTo(0f, h * 0.3f); for (x in 0..30) { val xx = w * x / 30; p.lineTo(xx, h * (0.25f + 0.1f * k) + sin(xx / w * 8 + t * 6.28f + k * 2) * h * 0.06f) }; p.lineTo(w, h * 0.75f); p.lineTo(0f, h * 0.75f); p.close()
                drawPath(p, Brush.verticalGradient(listOf(listOf(Color(0x8839FF14), Color(0x8800E5FF), Color(0x88B45CFF))[k], Color.Transparent))) } }
            "sakura" -> { drawRect(Brush.verticalGradient(listOf(Color(0xFF3B1E3F), Color(0xFF8E4A6B)))); repeat(30) { val x = (rnd.nextFloat() + t * (0.2f + rnd.nextFloat() * 0.3f)) % 1f; val y = (rnd.nextFloat() + t) % 1f
                drawOval(Color(0xFFFFB7D5).copy(alpha = 0.85f), Offset(x * w, y * h), Size(14f, 9f)) } }
            "altin" -> { drawRect(Brush.radialGradient(listOf(Color(0xFF5D4000), Color(0xFF1A1200)), center, w)); repeat(50) { val y = (rnd.nextFloat() - t * (0.3f + rnd.nextFloat() * 0.4f) + 2f) % 1f
                drawCircle(Color(0xFFFFD54F).copy(alpha = 0.3f + 0.6f * rnd.nextFloat()), 1.5f + rnd.nextFloat() * 2.5f, Offset(rnd.nextFloat() * w, y * h)) } }
            "lav" -> { drawRect(Brush.verticalGradient(listOf(Color(0xFF1A0000), Color(0xFF5A0A00), Color(0xFFFF3D00)))); repeat(14) { val x = rnd.nextFloat() * w; val ph = rnd.nextFloat()
                val y = h * (1f - ((t + ph) % 1f) * 0.5f); drawCircle(Color(0xFFFF9100).copy(alpha = 0.7f), 6f + 10f * rnd.nextFloat(), Offset(x, y)) } }
            "galaksi" -> { drawRect(Color(0xFF05010F)); val c = center
                for (i in 0 until 160) { val r0 = rnd.nextFloat(); val a = r0 * 18f + t * 6.28f * (1.2f - r0) + (i % 2) * 3.14f
                    drawCircle(Color.hsv((260f + r0 * 120f) % 360f, 0.5f, 1f).copy(alpha = 0.8f - r0 * 0.5f), 1.2f + 2f * (1 - r0), Offset(c.x + cos(a) * r0 * w * 0.7f, c.y + sin(a) * r0 * h * 0.35f)) } }
            "matrix" -> { drawRect(Color(0xFF000A02)); val cols = 22
                for (cI in 0 until cols) { val sp = 0.5f + rnd.nextFloat(); val off = rnd.nextFloat(); val head = ((t * sp + off) % 1f) * (h + 200f)
                    for (k in 0 until 12) drawRect(Color(0xFF00FF66).copy(alpha = (1f - k / 12f) * 0.8f), Offset(cI * w / cols + 4f, head - k * 16f), Size(w / cols * 0.45f, 10f)) } }
        }
    }

    /** Satin alinan giris sesleri (24 kHz PCM16). */
    private val cache = HashMap<String, ByteArray>()
    fun entrySound(look: String): ByteArray? = synchronized(cache) {
        cache.getOrPut(look) {
            val rate = 24000; val rnd = java.util.Random(3)
            fun buf(sec: Double, f: (Double) -> Double): ByteArray { val n = (sec * rate).toInt(); val o = ByteArray(n * 2)
                for (i in 0 until n) { val v = (f(i.toDouble() / rate).coerceIn(-1.0, 1.0) * 0.6 * 32767).toInt(); o[2 * i] = (v and 0xFF).toByte(); o[2 * i + 1] = ((v shr 8) and 0xFF).toByte() }; return o }
            fun s(f: Double, t: Double) = sin(2 * PI * f * t)
            when (look) {
                "lazer" -> buf(1.0) { t -> listOf(0.0, 0.3, 0.6).sumOf { st -> val x = t - st; if (x in 0.0..0.25) s(2400 * exp(-x * 9), x) * exp(-x * 6) * 0.6 else 0.0 } }
                "gong" -> buf(2.5) { t -> exp(-t * 1.2) * (s(110.0, t) + 0.6 * s(167.0, t) + 0.4 * s(239.0, t) + 0.2 * s(331.0, t)) / 2 }
                "buyu" -> buf(1.8) { t -> (0 until 8).sumOf { k -> val st = k * 0.12; val x = t - st; if (x >= 0) s(1200.0 + k * 220, x) * exp(-x * 5) * 0.35 else 0.0 } }
                "fanfar" -> buf(2.0) { t -> listOf(0.0 to 523.25, 0.25 to 659.25, 0.5 to 783.99, 0.75 to 1046.5).sumOf { (st, f) -> val x = t - st; if (x >= 0) (s(f, x) + 0.5 * s(2 * f, x) + 0.3 * s(3 * f, x)) * exp(-x * 1.6) * 0.3 else 0.0 } }
                "ejder" -> buf(2.4) { t -> val n = rnd.nextDouble() * 2 - 1; (n * exp(-t * 1.5) * 0.6 + s(60 + 30 * sin(t * 9), t) * exp(-t * 0.8) * 0.6) }
                else -> return@synchronized null
            }
        }
    }
}
