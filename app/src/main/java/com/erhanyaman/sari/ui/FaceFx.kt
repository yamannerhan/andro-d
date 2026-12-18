package com.erhanyaman.sari.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlin.math.sin

/**
 * Tek bir HD portre gorselinden (gomulu emblem_<id>) "canli" bir yuz uretir: resmi bozmadan
 * agiz bolgesi konusma seviyesine gore esner (DELI'deki teknikle ayni), gozler periyodik kirpar,
 * bas hafifce sallanir/nefes alir. Kol/bacak gibi ayri parcalar olmadigindan govde sabit kalir.
 *
 * @param rig karaktere ozel agiz/goz konumlari (fraksiyon, 0..1); verilmezse genel varsayilan kullanilir.
 */
data class FaceRig(
    val mouthTop: Float = 0.37f, val mouthBottom: Float = 0.45f, val mouthLeft: Float = 0.37f, val mouthRight: Float = 0.63f,
    val eyeLx: Float = 0.39f, val eyeRx: Float = 0.61f, val eyeY: Float = 0.285f, val eyeHalfW: Float = 0.055f,
)

/** Gercek zamanli yuz animasyonu (agiz + goz kirpma) alan karakterler: yeni HD portrelerle gelenler. */
val AnimatedFaceIds = setOf("diyetisyen", "fm", "falci", "erhan", "deli", "lina", "doktor", "avukat", "cocuk", "sporcu", "dede")

/** Karaktere gore ince ayarlanmis yuz konumlari; tanimlanmayanlar genel varsayilani kullanir. */
object FaceRigs {
    val BY_ID = mapOf(
        "doktor" to FaceRig(mouthTop = 0.40f, mouthBottom = 0.50f, mouthLeft = 0.33f, mouthRight = 0.62f, eyeLx = 0.33f, eyeRx = 0.60f, eyeY = 0.26f, eyeHalfW = 0.075f),
        "cocuk" to FaceRig(mouthTop = 0.50f, mouthBottom = 0.58f, mouthLeft = 0.40f, mouthRight = 0.60f, eyeLx = 0.40f, eyeRx = 0.60f, eyeY = 0.40f),
        "deli" to FaceRig(mouthTop = 0.44f, mouthBottom = 0.52f, mouthLeft = 0.38f, mouthRight = 0.60f, eyeLx = 0.37f, eyeRx = 0.58f, eyeY = 0.33f),
        "dede" to FaceRig(mouthTop = 0.42f, mouthBottom = 0.49f, mouthLeft = 0.44f, mouthRight = 0.66f, eyeLx = 0.46f, eyeRx = 0.63f, eyeY = 0.33f),
    )
    fun forId(id: String): FaceRig = BY_ID[id] ?: FaceRig()
}

/**
 * @param res karakterin emblem drawable kaynagi (portraitRes(id))
 */
@Composable
fun PortraitFace(res: Int, rig: FaceRig, level: Float, speaking: Boolean, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "face")
    val t by inf.animateFloat(0f, 1000f, infiniteRepeatable(tween(1_000_000, easing = LinearEasing)), label = "t")
    val talk = if (speaking) level.coerceIn(0f, 1f) else 0f
    val painter = painterResource(res)
    // Goz kirpma: 3.2 sn periyotta ~130 ms kapali
    val blinkPhase = (t * 0.312f) % 1f
    val blink = blinkPhase < 0.045f
    Box(modifier.graphicsLayer {
        rotationZ = sin(t * 1.3f) * 1.6f + (if (speaking) sin(t * 8f) * 2.2f * talk else 0f)
        translationY = if (speaking) sin(t * 9f) * 3.5f * talk else sin(t * 1.8f) * 1.6f
        val sc = 1f + 0.012f * sin(t * 2.4f) + 0.025f * talk
        scaleX = sc; scaleY = sc
    }) {
        Image(painter, null, Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
        // Agiz: ayni gorselin agiz bolgesi dikey esner (resim bozulmaz, konusuyormus gibi acilir-kapanir)
        if (talk > 0.02f) Image(painter, null, Modifier.fillMaxSize().clip(CircleShape).drawWithContent {
            val top = size.height * rig.mouthTop; val bottom = size.height * rig.mouthBottom
            clipRect(size.width * rig.mouthLeft, top, size.width * rig.mouthRight, bottom + size.height * 0.07f * talk) {
                val s = 1f + 0.5f * talk
                drawContext.transform.scale(1f, s, Offset(size.width * (rig.mouthLeft + rig.mouthRight) / 2f, top))
                this@drawWithContent.drawContent()
            }
        }, contentScale = ContentScale.Crop)
        // Goz kirpma: kapakmis gibi ince bir golge cizgisi
        if (blink) Canvas(Modifier.fillMaxSize()) {
            val l = Offset(size.width * rig.eyeLx, size.height * rig.eyeY); val r = Offset(size.width * rig.eyeRx, size.height * rig.eyeY)
            val hw = size.width * rig.eyeHalfW
            listOf(l, r).forEach { drawLine(Color(0xFF3A2A22).copy(alpha = 0.85f), Offset(it.x - hw, it.y), Offset(it.x + hw, it.y), strokeWidth = hw * 0.55f) }
        }
    }
}
