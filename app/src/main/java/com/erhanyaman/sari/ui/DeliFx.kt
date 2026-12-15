package com.erhanyaman.sari.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.sin
import kotlin.random.Random

/** Efekt adina gore ekranda patlayan komik yazi. */
private val SFX_WORDS = mapOf(
    "korna" to "DÜÜÜÜT!", "tren" to "ÇUF ÇUF!", "kahkaha" to "HAHAHA!", "aglama" to "UHUHUUU!", "islik" to "FİYUUUV!", "boing" to "BOİİİNG!",
    "sasirma" to "HAAA?!", "robot" to "BİP BOP!", "uzayli" to "VIUUUU!", "fren" to "CIIIIIRT!", "davul" to "BA DUM TSS!",
    "kikirdama" to "HİHİHİ!", "kayak" to "VUUUŞŞ!", "korku" to "😱", "ciglik" to "AAAAA!", "kosma" to "TIPIR TIPIR!", "oturma" to "PAT!",
    "gegirme" to "GEEERRP!", "alkis" to "👏👏👏", "horlama" to "ZZZ...", "oksuruk" to "ÖHÖ ÖHÖ!", "kapi" to "GIIICIRT!", "zil" to "DIN DON!",
    "patlama" to "KABOOM!", "sihir" to "✨ ZING ✨", "radyo" to "📻 DELİ FM!",
)

/**
 * DELİ'nin canli yuzu: resmi bozmadan uzerine animasyon. Konusurken agiz bolgesi esner (agiz acilip kapanir),
 * gozler (sol mavi, sag kirmizi) ses seviyesine gore parlar, bas hafifce sallanir; arada cilgin goz kirpmalari.
 */
@Composable
fun DeliFace(level: Float, speaking: Boolean, modifier: Modifier) {
    val inf = rememberInfiniteTransition(label = "deli")
    val t by inf.animateFloat(0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing)), label = "t")
    val talk = if (speaking) level.coerceIn(0f, 1f) else 0f
    val painter = painterResource(R.drawable.emblem_deli)
    Box(modifier.graphicsLayer {
        rotationZ = sin(t * 1.7f) * 2.5f + (if (speaking) sin(t * 9f) * 3f * talk else 0f)
        translationY = if (speaking) sin(t * 11f) * 6f * talk else sin(t * 2f) * 2f
        val sc = 1f + 0.02f * sin(t * 3.1f) + 0.05f * talk
        scaleX = sc; scaleY = sc
    }) {
        Image(painter, "DELİ", Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
        // Agiz: yalnizca agiz bolgesinin kopyasi dikey esnetilir (resim bozulmaz, agiz acilir gibi gorunur)
        if (talk > 0.02f) Image(painter, null, Modifier.fillMaxSize().clip(CircleShape).drawWithContent {
            val top = size.height * 0.635f; val bottom = size.height * 0.735f
            clipRect(size.width * 0.40f, top, size.width * 0.645f, bottom + size.height * 0.06f * talk) {
                val s = 1f + 0.55f * talk
                drawContext.transform.scale(1f, s, Offset(size.width * 0.52f, top))
                this@drawWithContent.drawContent()
            }
        }, contentScale = ContentScale.Crop)
        // Gozler
        Canvas(Modifier.fillMaxSize()) {
            val blink = ((t * 0.37f) % 1f) < 0.02f
            val flick = 0.35f + 0.25f * sin(t * 13f) + 0.9f * talk
            val l = Offset(size.width * 0.434f, size.height * 0.537f); val r = Offset(size.width * 0.604f, size.height * 0.537f)
            val rad = size.width * (0.06f + 0.03f * talk)
            if (blink) {
                listOf(l, r).forEach { drawLine(Color.Black, Offset(it.x - rad * 0.9f, it.y), Offset(it.x + rad * 0.9f, it.y), strokeWidth = rad * 0.8f) }
            } else {
                drawCircle(Brush.radialGradient(listOf(Color(0xFF7DD3FC).copy(alpha = flick.coerceIn(0f, 1f)), Color(0xFF2563EB).copy(alpha = 0.4f * flick), Color.Transparent), l, rad), rad, l)
                drawCircle(Brush.radialGradient(listOf(Color(0xFFFFA4A4).copy(alpha = flick.coerceIn(0f, 1f)), Color(0xFFFF1744).copy(alpha = 0.4f * flick), Color.Transparent), r, rad), rad, r)
            }
        }
    }
}

/**
 * DELİ aktifken ekran: kirmizi-mavi yanip sonen kenarlar, efektle birlikte patlayan komik yazilar, ekran sarsintisi, konfeti.
 */
@Composable
fun DeliOverlay(vm: MainViewModel, modifier: Modifier) {
    val app = vm.app
    val eff by app.voice.effect.collectAsState()
    val lines by app.voice.lines.collectAsState()
    val pops = remember { mutableStateListOf<Triple<String, Long, Offset>>() }
    val shake = remember { Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    fun pop(word: String) {
        pops += Triple(word, System.currentTimeMillis(), Offset(0.15f + Random.nextFloat() * 0.6f, 0.15f + Random.nextFloat() * 0.5f))
        if (pops.size > 5) pops.removeAt(0)
        scope.launch { shake.snapTo(1f); shake.animateTo(0f, spring(dampingRatio = 0.25f, stiffness = 300f)) }
    }
    LaunchedEffect(eff) { eff?.let { (k, at) -> if (System.currentTimeMillis() - at < 3000) pop(SFX_WORDS[k] ?: "!!!") } }
    // Konusmada kahkaha/aglama gecince de yazi patlar
    LaunchedEffect(lines.size) {
        val l = lines.lastOrNull() ?: return@LaunchedEffect
        if (!l.user) {
            val n = l.text.lowercase()
            when {
                n.contains("haha") || n.contains("hıhı") -> pop("HAHAHA!")
                n.contains("uhu") || n.contains("ağlı") -> pop("UHUHUUU!")
                n.contains("vıı") || n.contains("vıın") -> pop("VIIIIN!")
            }
        }
    }
    // Arada bir kendi kendine cilginlik
    LaunchedEffect(Unit) { while (true) { delay(9000L + Random.nextLong(9000)); if (Random.nextFloat() < 0.5f) pop(listOf("🤪", "HİHİHİ!", "ŞAKAA!", "😂", "BLIP!", "🎉").random()) } }
    val inf = rememberInfiniteTransition(label = "strobe")
    val st by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "s")
    BoxWithConstraints(modifier.graphicsLayer { translationX = shake.value * 18f * sin(shake.value * 40f); rotationZ = shake.value * 1.5f }) {
        val w = maxWidth; val h = maxHeight
        Canvas(Modifier.fillMaxSize()) {
            val red = Color(0xFFFF1744); val blue = Color(0xFF2979FF)
            val a = if (st < 0.5f) red else blue; val b = if (st < 0.5f) blue else red
            drawRect(Brush.horizontalGradient(listOf(a.copy(alpha = 0.35f), Color.Transparent), endX = size.width * 0.18f))
            drawRect(Brush.horizontalGradient(listOf(Color.Transparent, b.copy(alpha = 0.35f)), startX = size.width * 0.82f))
            drawRect(Brush.verticalGradient(listOf(b.copy(alpha = 0.18f), Color.Transparent), endY = size.height * 0.1f))
            drawRect(red.copy(alpha = 0.5f + 0.4f * sin(st * 6.28f)), style = Stroke(6f))
        }
        val now = System.currentTimeMillis()
        pops.forEach { (word, at, pos) -> androidx.compose.runtime.key(at) {
            val age = ((now - at) / 1600f).coerceIn(0f, 1f)
            if (age < 1f) {
                val sc = remember(at) { Animatable(0.2f) }
                LaunchedEffect(at) { sc.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = 400f)) }
                Text(word, modifier = Modifier.offset(w * pos.x - 60.dp, h * pos.y).graphicsLayer {
                    scaleX = sc.value; scaleY = sc.value; rotationZ = (pos.x - 0.5f) * 30f; alpha = 1f - age * age
                }, fontSize = 42.sp, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
                    style = TextStyle(brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFFF1744), Color(0xFF2979FF)))))
            }
        } }
        // yazilar kaybolsun diye yeniden ciz
        LaunchedEffect(pops.size) { while (pops.isNotEmpty()) { delay(1700); if (pops.isNotEmpty() && System.currentTimeMillis() - pops.first().second > 1600) pops.removeAt(0) } }
    }
}
