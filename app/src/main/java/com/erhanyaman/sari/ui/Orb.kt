package com.erhanyaman.sari.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import com.erhanyaman.sari.live.LiveState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** ERHAN AI halkasi: dalgalanan altin halkalar, olcek cizgileri, donen vurgu yaylari ve parlayan cekirdek. */
@Composable
fun Orb(state: LiveState, level: Float, accent: Color, highQuality: Boolean, modifier: Modifier = Modifier) {
    var t by remember { mutableFloatStateOf(0f) }
    var lv by remember { mutableFloatStateOf(0f) }
    val st by rememberUpdatedState(state)
    LaunchedEffect(highQuality) {
        var last = 0L
        var acc = 0f
        while (true) {
            withFrameNanos { now ->
                if (last != 0L) acc += (now - last) / 1e9f
                last = now
                // Performans modunda saniyede ~30 kare
                if (highQuality || acc >= 1f / 30f) {
                    val speed = when (st) { LiveState.THINKING, LiveState.CONNECTING -> 2.6f; LiveState.SPEAKING -> 1.6f; LiveState.OFF, LiveState.ERROR -> 0.25f; else -> 0.8f }
                    t += acc.coerceAtMost(0.1f) * speed
                    acc = 0f
                }
            }
        }
    }
    LaunchedEffect(level) { lv = lv * 0.55f + level * 0.45f }
    val on = state != LiveState.OFF && state != LiveState.ERROR
    Canvas(modifier) {
        val c = center
        val r = size.minDimension * 0.40f
        val dim = if (on) 1f else 0.45f
        val gold = Gold.copy(alpha = dim)
        val amp = 0.035f + lv * 0.14f + (if (state == LiveState.THINKING) 0.03f else 0f)

        // Arka plan isiltisi
        if (highQuality) drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = 0.10f * dim), Color.Transparent), c, r * 1.5f), r * 1.5f, c)
        drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE6B0).copy(alpha = (0.55f + lv * 0.4f) * dim), Gold.copy(alpha = 0.18f * dim), Color.Transparent), c, r * 0.48f), r * 0.48f, c)

        // Olcek cizgileri
        val rot = t * 4f
        for (i in 0 until 120) {
            val a = Math.toRadians((i * 3.0 + rot)).toFloat()
            val long = i % 10 == 0
            val r1 = r * 1.07f
            val r2 = r1 + if (long) r * 0.055f else r * 0.022f
            drawLine(gold.copy(alpha = (if (long) 0.55f else 0.28f) * dim),
                Offset(c.x + r1 * cos(a), c.y + r1 * sin(a)), Offset(c.x + r2 * cos(a), c.y + r2 * sin(a)),
                strokeWidth = if (long) 2.2f else 1.3f)
        }

        // Dalgalanan halkalar
        val rings = listOf(0.70f to 0.95f, 0.82f to 0.65f, 0.93f to 0.40f)
        rings.forEachIndexed { k, (base, alpha) ->
            val path = Path()
            val n = if (highQuality) 160 else 80
            for (j in 0..n) {
                val th = (j.toFloat() / n) * 2f * PI.toFloat()
                val w = sin(3 * th + t * (1.1f + k * 0.3f)) * 0.6f + sin(2 * th - t * (0.7f + k * 0.2f) + k) * 0.4f + sin(5 * th + t * 0.5f) * 0.15f
                val rr = r * base * (1f + amp * w)
                val p = Offset(c.x + rr * cos(th), c.y + rr * sin(th))
                if (j == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
            }
            path.close()
            if (highQuality) drawPath(path, Gold.copy(alpha = 0.10f * alpha * dim), style = Stroke(width = 7f))
            drawPath(path, Gold.copy(alpha = alpha * dim), style = Stroke(width = 2.2f))
        }

        // Donen vurgu yaylari
        fun arc(radius: Float, start: Float, sweep: Float, col: Color, w: Float) {
            val tl = Offset(c.x - radius, c.y - radius)
            if (highQuality) drawArc(col.copy(alpha = col.alpha * 0.25f), start, sweep, false, tl, Size(radius * 2, radius * 2), style = Stroke(w * 4, cap = StrokeCap.Round))
            drawArc(col, start, sweep, false, tl, Size(radius * 2, radius * 2), style = Stroke(w, cap = StrokeCap.Round))
        }
        arc(r * 1.16f, -60f + t * 22f, 95f, Gold.copy(alpha = 0.95f * dim), 5f)
        arc(r * 1.20f, 120f - t * 15f, 60f, Pink.copy(alpha = 0.85f * dim), 3.5f)
        arc(r * 1.16f, 150f + t * 22f, 40f, accent.copy(alpha = 0.7f * dim), 3f)

        // Cekirdek
        drawCircle(if (on) Color(0xFFFFF4DC) else Color(0xFF8D8A86), r * 0.075f * (1f + lv * 0.25f), c)
    }
}
