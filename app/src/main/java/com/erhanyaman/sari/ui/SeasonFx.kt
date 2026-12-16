package com.erhanyaman.sari.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.data.Season
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Mevsim / ozel gun efektleri: tum ekranlarin ustunde, dokunmayi engellemeden. */
@Composable
fun SeasonOverlay(hq: Boolean) {
    val st by Season.state.collectAsState()
    val kind = st.kind
    if (kind == "kapali") return
    val tr = rememberInfiniteTransition(label = "season")
    val t by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(24_000, easing = LinearEasing)), label = "t")
    val blink by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "b")
    val n = when (kind) { "kis", "yilbasi" -> if (hq) 70 else 35; "yaz", "bayram" -> if (hq) 18 else 10; else -> if (hq) 26 else 14 }
    val seeds = remember(kind, n) { val r = Random(kind.hashCode()); List(n) { floatArrayOf(r.nextFloat(), r.nextFloat(), r.nextFloat(), r.nextFloat()) } }
    Box(Modifier.fillMaxSize()) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            when (kind) {
                "kis", "yilbasi" -> seeds.forEach { s ->
                    val speed = 1f + s[2] * 2f
                    val y = ((s[1] + t * speed) % 1f) * (h + 20f) - 10f
                    val x = s[0] * w + sin((t * speed * 6f + s[3] * 6f) * PI.toFloat()) * 18f
                    drawCircle(Color.White.copy(alpha = 0.45f + s[3] * 0.45f), radius = 1.6.dp.toPx() + s[2] * 2.4.dp.toPx(), center = Offset(x, y))
                }
                "sonbahar" -> seeds.forEach { s ->
                    val y = ((s[1] + t * (1f + s[2])) % 1f) * (h + 40f) - 20f
                    val x = s[0] * w + sin((t * 8f + s[3] * 6f) * PI.toFloat()) * 30f
                    val c = listOf(Color(0xFFE8731C), Color(0xFFC0392B), Color(0xFFD4A017), Color(0xFF8E5A2B))[(s[3] * 4).toInt().coerceIn(0, 3)]
                    rotate(t * 720f * (s[2] - 0.5f) + s[3] * 360f, Offset(x, y)) { leaf(Offset(x, y), 7.dp.toPx() + s[2] * 5.dp.toPx(), c.copy(alpha = 0.8f)) }
                }
                "ilkbahar" -> seeds.forEach { s ->
                    val y = ((s[1] + t * (0.8f + s[2])) % 1f) * (h + 40f) - 20f
                    val x = s[0] * w + sin((t * 6f + s[3] * 6f) * PI.toFloat()) * 26f
                    rotate(t * 540f + s[3] * 360f, Offset(x, y)) {
                        drawOval(Color(0xFFFFB7D5).copy(alpha = 0.8f), Offset(x - 5.dp.toPx(), y - 3.dp.toPx()), Size(10.dp.toPx(), 6.dp.toPx()))
                    }
                }
                "yaz" -> {
                    drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0x55FFD54F), Color.Transparent), Offset(w * 0.92f, h * 0.06f), w * 0.45f),
                        radius = w * 0.45f, center = Offset(w * 0.92f, h * 0.06f))
                    seeds.forEach { s ->
                        val y = h - ((s[1] + t * (0.6f + s[2])) % 1f) * h
                        val a = 0.3f + 0.5f * (0.5f + 0.5f * sin((t * 20f + s[3] * 6f) * PI.toFloat()))
                        drawCircle(Color(0xFFFFE082).copy(alpha = a), 2.dp.toPx() + s[2] * 2.dp.toPx(), Offset(s[0] * w, y))
                    }
                }
                "bayram" -> {
                    // hilal ve parlayan yildizlar
                    val c = Offset(w * 0.12f, h * 0.09f); val r = 22.dp.toPx()
                    drawCircle(Color(0xFFFFD54F), r, c)
                    drawCircle(Color(0xFF050304), r * 0.86f, Offset(c.x + r * 0.42f, c.y - r * 0.1f))
                    seeds.forEach { s ->
                        val a = 0.25f + 0.75f * (0.5f + 0.5f * sin((t * 30f * (0.5f + s[2]) + s[3] * 6f) * PI.toFloat()))
                        star(Offset(s[0] * w, s[1] * h * 0.6f), 4.dp.toPx() + s[2] * 4.dp.toPx(), Color(0xFFFFD54F).copy(alpha = a))
                    }
                }
            }
            if (kind == "yilbasi") {
                // Ust kenarda yanip sonen yilbasi isiklari
                val cols = listOf(Color(0xFFFF3B30), Color(0xFF39E75F), Color(0xFFFFD54F), Color(0xFF2F9BFF))
                val count = 18
                val path = Path()
                for (i in 0..count) {
                    val x = w * i / count; val y = 30.dp.toPx() + sin(i * 0.9f) * 6.dp.toPx()
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(path, Color(0xFF1B5E20), style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                for (i in 0..count) {
                    val x = w * i / count; val y = 30.dp.toPx() + sin(i * 0.9f) * 6.dp.toPx() + 5.dp.toPx()
                    val on = ((blink * 3).toInt() + i) % 3 != 0
                    val col = cols[i % cols.size]
                    if (on) drawCircle(col.copy(alpha = 0.35f), 9.dp.toPx(), Offset(x, y))
                    drawCircle(if (on) col else col.copy(alpha = 0.35f), 3.5.dp.toPx(), Offset(x, y))
                }
            }
        }
    }
}

private fun DrawScope.leaf(c: Offset, s: Float, color: Color) {
    val p = Path().apply { moveTo(c.x, c.y - s); quadraticTo(c.x + s, c.y, c.x, c.y + s); quadraticTo(c.x - s, c.y, c.x, c.y - s); close() }
    drawPath(p, color)
    drawLine(Color(0x66000000), Offset(c.x, c.y - s), Offset(c.x, c.y + s), 1f)
}

private fun DrawScope.star(c: Offset, r: Float, color: Color) {
    val p = Path()
    for (i in 0 until 10) {
        val a = (i * 36 - 90) * PI / 180; val rr = if (i % 2 == 0) r else r * 0.42f
        val x = c.x + (rr * kotlin.math.cos(a)).toFloat(); val y = c.y + (rr * sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close(); drawPath(p, color)
}

/** Portrenin ustune Noel Baba sapkasi (portre kutusunun icine, basin ustune egik). */
fun DrawScope.santaHat() {
    val w = size.width; val h = size.height
    val body = Path().apply {
        moveTo(w * 0.18f, h * 0.30f)
        cubicTo(w * 0.30f, h * 0.02f, w * 0.62f, -h * 0.02f, w * 0.86f, h * 0.10f)
        quadraticTo(w * 0.74f, h * 0.16f, w * 0.80f, h * 0.30f)
        close()
    }
    drawPath(body, Color(0xFFD32F2F))
    drawPath(Path().apply { moveTo(w * 0.40f, h * 0.10f); cubicTo(w * 0.55f, h * 0.04f, w * 0.70f, h * 0.05f, w * 0.84f, h * 0.11f); lineTo(w * 0.80f, h * 0.14f); close() }, Color(0x33000000))
    rotate(-6f, Offset(w * 0.5f, h * 0.31f)) {
        drawRoundRect(Color.White, Offset(w * 0.12f, h * 0.26f), Size(w * 0.74f, h * 0.10f), CornerRadius(h * 0.05f))
    }
    drawCircle(Color.White, w * 0.065f, Offset(w * 0.87f, h * 0.11f))
}

/** Ana sayfada basligin altinda, hicbir seyle cakismadan duran kutlama seridi (renk/boyut yoneticiden). */
@Composable
fun SeasonBanner() {
    val st by Season.state.collectAsState()
    if (st.text.isBlank() || st.kind == "kapali") return
    val deco = decoFor(st.kind)
    val col = Color(st.color)
    Text("${deco.first} ${st.text} ${deco.second}".trim(), color = col, fontWeight = FontWeight.Black, fontSize = st.size.sp, maxLines = 2,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
            .background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color(0xCC0B1220), Color(0xE6101A2E), Color(0xCC0B1220))), RoundedCornerShape(14.dp))
            .border(1.dp, col.copy(alpha = 0.6f), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 4.dp))
}

/** Isim plakasi ve serit icin mevsim susleri. */
fun decoFor(kind: String): Pair<String, String> = when (kind) {
    "yilbasi" -> "🎄" to "🎁"; "kis" -> "❄️" to "⛄"; "ilkbahar" -> "🌸" to "🌷"; "yaz" -> "☀️" to "🌴"; "sonbahar" -> "🍂" to "🍁"; "bayram" -> "🌙" to "⭐"; else -> "" to ""
}

/** Isim plakasinin ustune kar ortusu (kis/yilbasi) veya mevsim suslemesi cizer. */
fun DrawScope.plateDeco(kind: String) {
    val w = size.width; val h = size.height
    when (kind) {
        "kis", "yilbasi" -> {
            val p = Path().apply {
                moveTo(h * 0.35f, h * 0.10f)
                var x = h * 0.35f; var i = 0
                while (x < w - h * 0.35f) { val nx = minOf(x + h * 0.45f, w - h * 0.35f); quadraticTo((x + nx) / 2, h * (if (i % 2 == 0) 0.42f else 0.30f), nx, h * 0.10f); x = nx; i++ }
                lineTo(w - h * 0.35f, 0f); lineTo(h * 0.35f, 0f); close()
            }
            drawPath(p, Color.White.copy(alpha = 0.92f))
            if (kind == "yilbasi") {
                val cols = listOf(Color(0xFFFF3B30), Color(0xFFFFD54F), Color(0xFF39E75F), Color(0xFF2F9BFF))
                var x = h * 0.6f; var k = 0
                while (x < w - h * 0.5f) { drawCircle(cols[k % 4], h * 0.07f, Offset(x, h * 0.92f)); x += h * 0.55f; k++ }
            }
        }
        "bayram" -> { var x = h * 0.6f; while (x < w - h * 0.5f) { drawCircle(Color(0xFFFFD54F).copy(alpha = 0.8f), h * 0.05f, Offset(x, h * 0.06f)); x += h * 0.5f } }
        "ilkbahar" -> { var x = h * 0.6f; var k = 0; while (x < w - h * 0.5f) { drawCircle(if (k++ % 2 == 0) Color(0xFFFFB7D5) else Color.White, h * 0.06f, Offset(x, h * 0.06f)); x += h * 0.6f } }
        "sonbahar" -> { var x = h * 0.6f; var k = 0; while (x < w - h * 0.5f) { leaf(Offset(x, h * 0.08f), h * 0.12f, if (k++ % 2 == 0) Color(0xFFE8731C) else Color(0xFFD4A017)); x += h * 0.7f } }
        else -> Unit
    }
}
