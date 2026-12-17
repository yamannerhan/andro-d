package com.erhanyaman.sari.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.R
import com.erhanyaman.sari.live.Chip
import kotlin.math.abs
import kotlin.math.sin

/** Neon cam kart: koyu degrade zemin, isikli kenarlik ve hafif dis parilti. */
fun Modifier.neon(color: Color = AccentState.color, radius: Dp = 18.dp, glow: Boolean = true, fill: Boolean = true): Modifier {
    val shape = RoundedCornerShape(radius)
    var m = this
    if (glow) m = m.shadow(10.dp, shape, ambientColor = color, spotColor = color)
    if (fill) m = m.background(Brush.verticalGradient(listOf(Color(0xFF1D0C12), Color(0xFF0C0608))), shape)
    return m.border(1.3.dp, Brush.linearGradient(listOf(color, color.copy(alpha = 0.55f), NeonPurple.copy(alpha = 0.75f))), shape)
}

@Composable
fun Backdrop(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxSize()) {
        drawRect(Color(0xFF050304))
        drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = 0.16f), Color.Transparent), Offset(size.width * 0.5f, size.height * 0.08f), size.width * 0.9f))
        drawCircle(Brush.radialGradient(listOf(NeonPurple.copy(alpha = 0.10f), Color.Transparent), Offset(size.width, size.height * 0.75f), size.width * 0.8f))
        drawCircle(Brush.radialGradient(listOf(Gold.copy(alpha = 0.08f), Color.Transparent), Offset(0f, size.height), size.width * 0.8f))
    }
}

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)?, trailing: @Composable (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)) {
        if (onBack != null) Icon(Icons.AutoMirrored.Filled.ArrowBackIos, "Geri", tint = Gold,
            modifier = Modifier.align(Alignment.CenterStart).size(40.dp).clip(CircleShape).clickable { onBack() }.padding(10.dp))
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        if (trailing != null) Box(Modifier.align(Alignment.CenterEnd)) { trailing() }
    }
}

/** Taç sembolu (neon cizgi). */
@Composable
fun Crown(color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width; val h = size.height
        val p = Path().apply {
            moveTo(w * 0.08f, h * 0.82f); lineTo(w * 0.12f, h * 0.30f); lineTo(w * 0.34f, h * 0.58f); lineTo(w * 0.5f, h * 0.15f)
            lineTo(w * 0.66f, h * 0.58f); lineTo(w * 0.88f, h * 0.30f); lineTo(w * 0.92f, h * 0.82f); close()
        }
        drawPath(p, color.copy(alpha = 0.25f), style = Stroke(width = h * 0.16f))
        drawPath(p, color, style = Stroke(width = h * 0.07f))
        listOf(0.12f to 0.24f, 0.5f to 0.09f, 0.88f to 0.24f).forEach { (x, y) -> drawCircle(color, h * 0.07f, Offset(w * x, h * y)) }
    }
}

@Composable
fun Logo(size: TextUnit = 34.sp) {
    Text(
        "EROAİ", fontSize = size, fontWeight = FontWeight.Black, fontStyle = FontStyle.Italic,
        style = TextStyle(
            brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFFFD6DE), Gold)),
            shadow = Shadow(Gold, Offset.Zero, 24f),
        ),
    )
}

fun portraitRes(id: String): Int? = when (id) {
    "erhan" -> R.drawable.emblem_erhan
    "lina" -> R.drawable.emblem_lina
    "dede" -> R.drawable.emblem_dede
    "diyetisyen" -> R.drawable.emblem_diyetisyen
    "falci" -> R.drawable.emblem_falci
    "ogretmen" -> R.drawable.emblem_ogretmen
    "cocuk" -> R.drawable.emblem_cocuk
    "sporcu" -> R.drawable.emblem_sporcu
    "doktor" -> R.drawable.emblem_doktor
    "avukat" -> R.drawable.emblem_avukat
    "teknoloji" -> R.drawable.emblem_teknoloji
    "uzman" -> R.drawable.emblem_uzman
    "furkan" -> R.drawable.emblem_furkan
    "deli" -> R.drawable.emblem_deli
    "fm" -> R.drawable.emblem_fm
    "dayi" -> R.drawable.emblem_dayi
    else -> null
}

/** Karakter portresi (ozel karakterlerde bas harf). */
@Composable
fun Portrait(chip: Chip, modifier: Modifier, shape: androidx.compose.ui.graphics.Shape = CircleShape, withCostume: Boolean = true) {
    val res = portraitRes(chip.id)
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val custom = androidx.compose.runtime.remember(chip.id, CharacterImages.version) {
        val f = CharacterImages.file(ctx, chip.id)
        if (f.exists()) runCatching { android.graphics.BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() else null
    }
    val season by com.erhanyaman.sari.data.Season.state.collectAsState()
    val eq by com.erhanyaman.sari.shop.Shop.equipped.collectAsState()
    val costume = if (withCostume) eq[chip.id]?.get(com.erhanyaman.sari.shop.Shop.Kind.KOSTUM)?.let { com.erhanyaman.sari.shop.Shop.item(it) } else null
    val ct = if (costume != null) androidx.compose.animation.core.rememberInfiniteTransition(label = "cos").animateFloat(0f, 1f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(6000, easing = androidx.compose.animation.core.LinearEasing)), label = "ct").value else 0f
    Box(modifier.clip(shape).background(Brush.radialGradient(listOf(Color(chip.color).copy(alpha = 0.6f), Color(0xFF0A0506))))
        .drawWithContent {
            drawContent()
            // Magazadan alinan kostum varsa o takilir; yoksa yilbasi sapkasi
            if (costume != null) with(com.erhanyaman.sari.shop.Costumes) { costume(costume.look, ct, Color(chip.color)) }
            else if (season.hats) santaHat()
        }, contentAlignment = Alignment.Center) {
        if (custom != null) Image(custom, chip.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
        else if (res != null) Image(painterResource(res), chip.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Text(chip.name.take(1), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black)
    }
}

/** Ses dalgasi (seviyeye ve zamana gore). */
@Composable
fun Waveform(level: Float, color: Color = Gold, modifier: Modifier = Modifier, bars: Int = 41) {
    val t = rememberInfiniteTransition(label = "wave")
    val ph by t.animateFloat(0f, 6.283f, infiniteRepeatable(tween(1400, easing = LinearEasing)), label = "ph")
    Canvas(modifier) {
        val mid = size.height / 2
        val step = size.width / bars
        for (i in 0 until bars) {
            val x = step * i + step / 2
            val center = 1f - abs(i - bars / 2f) / (bars / 2f)
            val a = (0.12f + level.coerceIn(0f, 1f) * 0.88f) * center * (0.55f + 0.45f * sin(ph + i * 0.7f))
            val h = (size.height * 0.08f + size.height * 0.9f * a) / 2
            drawLine(color.copy(alpha = 0.35f), Offset(x, mid - h * 1.15f), Offset(x, mid + h * 1.15f), strokeWidth = step * 0.7f)
            drawLine(color, Offset(x, mid - h), Offset(x, mid + h), strokeWidth = step * 0.35f)
        }
        drawLine(color.copy(alpha = 0.7f), Offset(0f, mid), Offset(size.width, mid), strokeWidth = 1.5f)
    }
}

@Composable
fun NeonRow(icon: @Composable () -> Unit, title: String, sub: String = "", color: Color = Gold, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().neon(color, 16.dp).clip(RoundedCornerShape(16.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(42.dp), contentAlignment = Alignment.Center) { icon() }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (sub.isNotBlank()) Text(sub, color = Color(0xFFCFC6CB), fontSize = 12.5.sp, maxLines = 2)
        }
        Icon(Icons.Filled.ChevronRight, null, tint = Color(0xFFCFC6CB))
    }
}

@Composable
fun IconGlyph(icon: ImageVector, color: Color = Gold, size: Dp = 30.dp) = Icon(icon, null, tint = color, modifier = Modifier.size(size))

@Composable
fun EmojiGlyph(e: String, size: TextUnit = 26.sp) = Text(e, fontSize = size)

@Composable
fun GridButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, color: Color = Gold, onClick: () -> Unit) {
    Column(
        modifier.neon(color, 14.dp).clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(38.dp).border(1.4.dp, color.copy(alpha = 0.8f), RoundedCornerShape(10.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Text(label, color = Color.White, fontSize = 11.5.sp, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Iki/uc secenekli hap sekme. */
@Composable
fun PillTabs(options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { i, o ->
            val sel = i == selected
            Box(
                Modifier.weight(1f).height(38.dp)
                    .then(if (sel) Modifier.shadow(10.dp, RoundedCornerShape(19.dp), spotColor = Gold, ambientColor = Gold) else Modifier)
                    .background(if (sel) Brush.horizontalGradient(listOf(Gold, Gold.copy(alpha = 0.75f))) else Brush.horizontalGradient(listOf(Color(0xFF1A0C12), Color(0xFF120910))), RoundedCornerShape(19.dp))
                    .border(1.2.dp, if (sel) Gold else NeonPurple.copy(alpha = 0.6f), RoundedCornerShape(19.dp))
                    .clip(RoundedCornerShape(19.dp)).clickable { onSelect(i) },
                contentAlignment = Alignment.Center,
            ) { Text(o, color = Color.White, fontSize = 14.sp, fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium) }
        }
    }
}

@Composable
fun SectionTitle(t: String) = Text(t, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
