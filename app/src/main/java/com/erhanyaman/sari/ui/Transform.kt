package com.erhanyaman.sari.ui

import kotlinx.coroutines.launch
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.live.Chip
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Karakter "takma" animasyonu: 1) eski karakterin etrafinda enerji halkasi 2) karakter isiga donusur
 * 3) ortada ses dalgasi 4) yeni portre parcaciklarla olusur 5) yeni renk halkasi yanar. Performans modunda sade.
 */
@Composable
fun TransformOverlay(vm: MainViewModel) {
    val app = vm.app
    val tr by app.voice.transition.collectAsState()
    val pair = tr ?: return
    val (from, to) = pair
    val hq = app.settings.highQuality
    val t = remember(pair) { Animatable(0f) }
    val dur = if (hq) 2300 else 1700
    LaunchedEffect(pair) {
        t.snapTo(0f)
        app.sfx.transform(from, to, dur)
        if (to.id == "deli") kotlinx.coroutines.MainScope().launch {
            // DELİ girisi: korna, boing ve kahkaha
            com.erhanyaman.sari.live.DeliSfx.pcm("korna")?.let { app.sfx.playPcm24(it) }
            kotlinx.coroutines.delay((dur * 0.55f).toLong()); com.erhanyaman.sari.live.DeliSfx.pcm("boing")?.let { app.sfx.playPcm24(it) }
            kotlinx.coroutines.delay(500); com.erhanyaman.sari.live.DeliSfx.pcm("kahkaha")?.let { app.sfx.playPcm24(it) }
        }
        t.animateTo(1f, tween(dur, easing = LinearEasing))
        app.voice.transition.value = null
    }
    val v = t.value
    val shards = remember(pair) { List(if (hq) 60 else 28) { Triple(Random.nextFloat() * 2f * PI.toFloat(), 0.4f + Random.nextFloat() * 0.8f, Random.nextFloat()) } }
    val particles = remember(pair) { List(if (hq) 140 else 40) { Triple(Random.nextFloat() * 2f * PI.toFloat(), 0.6f + Random.nextFloat() * 0.9f, Random.nextFloat()) } }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = (if (v < 0.9f) 0.88f else (1f - v) * 8.8f).coerceIn(0f, 0.88f))), contentAlignment = Alignment.Center) {
        val cFrom = Color(from.color); val cTo = Color(to.color)
        fun seg(a: Float, b: Float) = ((v - a) / (b - a)).coerceIn(0f, 1f)
        val ring1 = seg(0f, 0.18f); val dissolve = seg(0.15f, 0.40f); val wave = seg(0.33f, 0.58f); val form = seg(0.52f, 0.82f); val ring2 = seg(0.78f, 0.95f)
        Canvas(Modifier.fillMaxWidth().size(360.dp)) {
            val c = center; val r = size.minDimension * 0.30f
            // 1) enerji halkasi
            if (dissolve < 1f) {
                drawCircle(cFrom.copy(alpha = 0.9f * (1f - dissolve)), r * (1f + 0.15f * ring1), c, style = Stroke(6f + 10f * ring1))
                drawCircle(Brush.radialGradient(listOf(cFrom.copy(alpha = 0.5f * ring1), Color.Transparent), c, r * 1.5f), r * 1.5f, c)
            }
            // 2b) PATLAMA: eski cip parcalara ayrilir, sok dalgasi yayilir
            val boom = seg(0.26f, 0.60f)
            if (boom > 0f && boom < 1f) {
                val ease = 1f - (1f - boom) * (1f - boom)
                for (k in 0 until 3) {
                    val rr = r * (0.4f + 2.6f * ease * (1f - 0.18f * k))
                    drawCircle((if (k == 1) Color.White else cFrom).copy(alpha = (1f - boom) * (0.9f - 0.25f * k)), rr, c, style = Stroke(14f * (1f - boom) + 2f))
                }
                drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * (1f - boom)), cFrom.copy(alpha = 0.6f * (1f - boom)), Color.Transparent), c, r * (0.5f + 1.5f * ease)), r * (0.5f + 1.5f * ease), c)
                shards.forEach { (ang, sp, sz) ->
                    val d = r * (0.3f + 3.2f * sp * ease)
                    val p0 = Offset(c.x + d * cos(ang), c.y + d * sin(ang))
                    val tail = Offset(c.x + (d - r * 0.35f * sp) * cos(ang), c.y + (d - r * 0.35f * sp) * sin(ang))
                    drawLine(cFrom.copy(alpha = 1f - boom), tail, p0, strokeWidth = 3f + 5f * sz)
                    drawCircle(Color.White.copy(alpha = (1f - boom) * 0.9f), 2f + 3f * sz, p0)
                }
            }
            // 2) isiga donusum
            if (dissolve > 0f && dissolve < 1f) drawCircle(Color.White.copy(alpha = 0.8f * sin(dissolve * PI.toFloat())), r * (1f - 0.7f * dissolve), c)
            // 3) ses dalgasi
            if (wave > 0f && form < 1f) {
                val a = sin(wave * PI.toFloat()).coerceAtLeast(0.2f) * (1f - form)
                for (i in 0 until 48) {
                    val x = size.width * (i + 0.5f) / 48
                    val h = r * 0.9f * a * (0.3f + 0.7f * sin(i * 0.55f + v * 30f).let { it * it }) * (1f - kotlin.math.abs(i - 24f) / 26f)
                    drawLine(Color.White.copy(alpha = 0.9f), Offset(x, c.y - h), Offset(x, c.y + h), strokeWidth = 3f)
                }
            }
            // 4) parcaciklar yeni karaktere toplanir
            if (form > 0f && ring2 < 1f) particles.forEach { (ang, dist, ph) ->
                val k = (form * 1.15f - ph * 0.15f).coerceIn(0f, 1f)
                val d = r * (dist * 2.4f * (1f - k) + 0.85f * k)
                val a2 = ang + (1f - k) * 2f
                drawCircle(cTo.copy(alpha = (0.3f + 0.7f * k) * (1f - ring2)), 2.5f + 2f * (1f - k), Offset(c.x + d * cos(a2), c.y + d * sin(a2)))
            }
            // 5) renk halkasi
            if (ring2 > 0f) {
                drawCircle(Brush.radialGradient(listOf(cTo.copy(alpha = 0.45f * ring2), Color.Transparent), c, r * 1.6f), r * 1.6f, c)
                drawArc(cTo, -90f, 360f * ring2, false, Offset(c.x - r * 1.08f, c.y - r * 1.08f), androidx.compose.ui.geometry.Size(r * 2.16f, r * 2.16f), style = Stroke(9f))
            }
        }
        // DELİ: kirmizi-mavi cakan neon ve yukaridan dusup ziplayan huni sapka
        if (to.id == "deli") Canvas(Modifier.fillMaxSize()) {
            val flash = ((v * 14f).toInt() % 2 == 0)
            drawRect((if (flash) Color(0xFFFF1744) else Color(0xFF2979FF)).copy(alpha = 0.22f * (1f - v)))
            val drop = seg(0.45f, 0.75f)
            val bounce = if (drop < 1f) drop * drop else 1f - 0.08f * kotlin.math.abs(sin((v - 0.75f) * 30f)) * (1f - v)
            val cx = size.width / 2f; val hatH = size.minDimension * 0.22f
            val y = -hatH + (size.height * 0.5f - size.minDimension * 0.28f + hatH) * bounce
            if (drop > 0f) {
                val p = androidx.compose.ui.graphics.Path().apply { moveTo(cx, y - hatH); lineTo(cx - hatH * 0.75f, y); lineTo(cx + hatH * 0.75f, y); close() }
                drawPath(p, Brush.horizontalGradient(listOf(Color(0xFF9CA3AF), Color(0xFFF3F4F6), Color(0xFF6B7280)), startX = cx - hatH, endX = cx + hatH))
                drawRect(Color(0xFFD1D5DB), Offset(cx - hatH * 0.09f, y - hatH * 1.25f), androidx.compose.ui.geometry.Size(hatH * 0.18f, hatH * 0.3f))
                drawCircle(Color(0xFFFF1744), hatH * 0.08f, Offset(cx, y - hatH * 0.45f))
            }
        }
        // portreler
        if (dissolve < 1f) {
            val m = ColorMatrix().apply { val b = 1f + dissolve * 2.5f; setToScale(b, b, b, 1f) }
            Box(Modifier.size(200.dp).alpha(1f - dissolve).scale(1f - 0.3f * dissolve)) {
                PortraitFiltered(from, ColorFilter.colorMatrix(m))
            }
        }
        if (form > 0.2f) Box(Modifier.size(240.dp).alpha(((form - 0.2f) / 0.5f).coerceIn(0f, 1f)).graphicsLayer { scaleX = 0.8f + 0.2f * form; scaleY = 0.8f + 0.2f * form }) {
            // Dijital gozler once karanlikta acilir, sonra amblemin tamami belirir
            val eyes = seg(0.55f, 0.68f)
            val m = ColorMatrix().apply { val b = 0.25f + 0.75f * eyes; setToScale(b, b, b, 1f) }
            PortraitFiltered(to, ColorFilter.colorMatrix(m))
            Canvas(Modifier.fillMaxSize()) {
                val ey = size.height * 0.47f
                val open = sin(eyes * PI.toFloat())
                if (open > 0.01f) for (ex in listOf(size.width * 0.34f, size.width * 0.66f)) {
                    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * open), cTo.copy(alpha = 0.7f * open), Color.Transparent), Offset(ex, ey), size.width * 0.13f), size.width * 0.13f, Offset(ex, ey))
                    drawLine(cTo.copy(alpha = open), Offset(ex - size.width * 0.12f * open, ey), Offset(ex + size.width * 0.12f * open, ey), strokeWidth = 4f)
                }
            }
        }
        if (ring2 > 0.3f) Text("${to.name} TAKILDI", color = cTo, fontSize = 20.sp, fontWeight = FontWeight.Black,
            modifier = Modifier.align(Alignment.BottomCenter).alpha(ring2).graphicsLayer { translationY = -220f })
    }
}

@Composable
private fun PortraitFiltered(chip: Chip, filter: ColorFilter) {
    val res = portraitRes(chip.id)
    if (res != null) androidx.compose.foundation.Image(
        androidx.compose.ui.res.painterResource(res), null, Modifier.fillMaxSize().background(Color.Black, CircleShape).let { it.then(Modifier.graphicsLayer { clip = true; shape = CircleShape }) },
        contentScale = androidx.compose.ui.layout.ContentScale.Crop, colorFilter = filter,
    ) else Portrait(chip, Modifier.fillMaxSize())
}
