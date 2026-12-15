package com.erhanyaman.sari.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Karaktere ozel hafif atmosfer efekti: Falci'da mor duman, Dede'de kor parcaciklari, Cocukta renkli baloncuklar. */
@Composable
fun AmbientFx(chipId: String, color: Color, modifier: Modifier) {
    val kind = when (chipId) { "falci" -> 1; "dede" -> 2; "cocuk" -> 3; else -> 0 }
    if (kind == 0) return
    val inf = rememberInfiniteTransition(label = "fx")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "t")
    val seeds = remember(kind) { List(if (kind == 1) 14 else 26) { floatArrayOf(Random.nextFloat(), Random.nextFloat(), 0.5f + Random.nextFloat(), Random.nextFloat()) } }
    Canvas(modifier) {
        val w = size.width; val h = size.height
        seeds.forEach { (x0, ph, sp, sz) ->
            val k = (t * sp + ph) % 1f
            when (kind) {
                1 -> { // duman: buyuk, yavas yukselen, yanlara salinan yumusak bulutlar
                    val x = w * (x0 + 0.08f * sin((k * 2f + ph) * 2f * PI.toFloat()))
                    val y = h * (1.05f - 0.9f * k)
                    val r = w * (0.18f + 0.22f * sz) * (0.6f + 0.6f * k)
                    val a = 0.20f * sin(k * PI.toFloat())
                    drawCircle(Brush.radialGradient(listOf(Color(0xFFB57BFF).copy(alpha = a), color.copy(alpha = a * 0.5f), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
                }
                2 -> { // kor: kucuk turuncu kivilcimlar
                    val x = w * (x0 + 0.03f * sin(k * 9f + ph * 6f))
                    val y = h * (1.0f - k)
                    val a = 0.8f * sin(k * PI.toFloat())
                    drawCircle(Color(0xFFFFA235).copy(alpha = a), 2f + 4f * sz, Offset(x, y))
                    drawCircle(Color(0xFFFF5A00).copy(alpha = a * 0.25f), 8f + 10f * sz, Offset(x, y))
                }
                else -> { // baloncuk
                    val x = w * (x0 + 0.05f * sin(k * 6f + ph * 5f))
                    val y = h * (1.05f - 1.1f * k)
                    val c = listOf(Color(0xFFFF4D3D), Color(0xFF2F8CFF), Color(0xFFFFD23F), Color(0xFF39E75F))[(sz * 4).toInt().coerceIn(0, 3)]
                    drawCircle(c.copy(alpha = 0.35f * sin(k * PI.toFloat())), 6f + 14f * sz, Offset(x, y), style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
                }
            }
        }
    }
}
