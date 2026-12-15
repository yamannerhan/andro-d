package com.erhanyaman.sari.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.live.Chip
import kotlin.random.Random

/** Takilabilir "cip" karti: el yazisi etiket, renkli devre deseni ve altin pinler. */
@Composable
fun ChipCard(chip: Chip, selected: Boolean, onClick: () -> Unit) {
    val color = Color(chip.color)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Column(
            Modifier.width(112.dp)
                .then(if (selected) Modifier.shadow(22.dp, RoundedCornerShape(20.dp), ambientColor = Gold, spotColor = Gold) else Modifier)
                .background(Color(0xFF1C1B1A), RoundedCornerShape(20.dp))
                .border(if (selected) 2.dp else 1.5.dp, if (selected) Gold.copy(alpha = 0.7f) else Color(0xFF3A3936), RoundedCornerShape(20.dp))
                .clip(RoundedCornerShape(20.dp))
                .clickable(onClick = onClick)
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.fillMaxWidth().height(36.dp).background(Color(0xFFF4F2EE), RoundedCornerShape(6.dp)), contentAlignment = Alignment.Center) {
                Text(chip.name, color = Color(0xFF151515), fontFamily = FontFamily.Cursive, fontWeight = FontWeight.Bold,
                    fontStyle = FontStyle.Italic, fontSize = if (chip.name.length > 7) 15.sp else 19.sp, maxLines = 1, textAlign = TextAlign.Center)
            }
            CircuitPanel(chip.id, color, Modifier.fillMaxWidth().height(84.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(7) { Box(Modifier.size(9.dp, 10.dp).background(Color(0xFFD9B44A), RoundedCornerShape(2.dp))) }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(if (selected) "TAKILI" else " ", color = Gold, fontFamily = FontFamily.Monospace, letterSpacing = 4.sp, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun CircuitPanel(seed: String, color: Color, modifier: Modifier) {
    val lines = remember(seed) {
        val rnd = Random(seed.hashCode())
        List(9) {
            val x = rnd.nextFloat(); val y = rnd.nextFloat()
            val horizontal = rnd.nextBoolean()
            val len = 0.2f + rnd.nextFloat() * 0.5f
            val bend = rnd.nextFloat() * 0.3f
            listOf(x, y, if (horizontal) 1f else 0f, len, bend)
        }
    }
    Canvas(modifier.clip(RoundedCornerShape(12.dp))) {
        drawRect(Brush.linearGradient(listOf(color.copy(alpha = 0.85f), color.copy(alpha = 0.45f)), Offset.Zero, Offset(size.width, size.height)))
        val lc = androidx.compose.ui.graphics.lerp(color, Color.White, 0.55f)
        lines.forEach { (x, y, h, len, bend) ->
            val a = Offset(x * size.width, y * size.height)
            val b = if (h > 0.5f) Offset(minOf(size.width, a.x + len * size.width), a.y) else Offset(a.x, minOf(size.height, a.y + len * size.height))
            val cpt = if (h > 0.5f) Offset(b.x, minOf(size.height, b.y + bend * size.height)) else Offset(minOf(size.width, b.x + bend * size.width), b.y)
            drawLine(lc, a, b, strokeWidth = 2.2f)
            drawLine(lc, b, cpt, strokeWidth = 2.2f)
            drawCircle(lc, 4f, a)
            drawCircle(lc, 3.5f, cpt)
        }
    }
}
