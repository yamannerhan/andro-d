package com.erhanyaman.sari.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Tema vurgu rengi (varsayilan neon kirmizi); Tema & Profil ekranindan degisir. */
object AccentState { var color by androidx.compose.runtime.mutableStateOf(Color(0xFFFF2D55)) }
val Gold: Color get() = AccentState.color
val RealGold = Color(0xFFF5B942)
val NeonPurple = Color(0xFF9B3DFF)
val GoldDeep = Color(0xFFFF9F0A)
val GoldSoft = Color(0xFFFFE27A)
val Black = Color(0xFF080706)
val Anthracite = Color(0xFF12110F)
val Anthracite2 = Color(0xFF201F1A)

private val Dark = darkColorScheme(
    primary = Gold, onPrimary = Black, secondary = GoldSoft, onSecondary = Black,
    tertiary = GoldDeep, background = Black, onBackground = Color(0xFFF3EEDC),
    surface = Anthracite, onSurface = Color(0xFFF3EEDC), surfaceVariant = Anthracite2,
    onSurfaceVariant = Color(0xFFBDB59A), outline = Color(0xFF4A4636), error = Color(0xFFFF7A7A),
    surfaceContainer = Anthracite, surfaceContainerHigh = Anthracite2, surfaceContainerHighest = Color(0xFF2A2822),
)
private val Light = lightColorScheme(
    primary = Color(0xFF8A6500), onPrimary = Color.White, secondary = Color(0xFFB8860B), onSecondary = Color.White,
    tertiary = GoldDeep, background = Color(0xFFFBF7EC), onBackground = Color(0xFF1C1B17),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1C1B17), surfaceVariant = Color(0xFFF1EAD5),
    onSurfaceVariant = Color(0xFF5E5843), outline = Color(0xFFC9BE9B),
)

@Composable
fun SariTheme(mode: String, content: @Composable () -> Unit) {
    val dark = when (mode) { "light" -> false; "dark" -> true; else -> isSystemInDarkTheme() }
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(26.dp)),
        content = content,
    )
}

val CardFill = Color(0xFF160A0E)
val CardBorder: Color get() = AccentState.color.copy(alpha = 0.55f)
val GoldLine = Color(0xFF6B5225)
val Pink = Color(0xFFE0577F)
val TextDim = Color(0xFF8E887C)
