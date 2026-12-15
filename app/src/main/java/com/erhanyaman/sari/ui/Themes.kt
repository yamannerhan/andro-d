package com.erhanyaman.sari.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Hareketli temalar. accent: uygulamanin vurgu rengi. */
data class ThemeDef(val id: String, val name: String, val kind: Int, val a: Long, val b: Long, val accent: Long)

object Themes {
    const val WAVES = 0; const val SMOKE = 1; const val SPACE = 2; const val FOREST = 3; const val MATRIX = 4
    val ALL = listOf(
        ThemeDef("klasik_mavi", "Klasik Mavi", WAVES, 0xFF1E6BFF, 0xFF22D3EE, 0xFF38BDF8),
        ThemeDef("mor_enerji", "Mor Enerji", WAVES, 0xFF7C3AED, 0xFFE879F9, 0xFFC084FC),
        ThemeDef("kirmizi_ates", "Kırmızı Ateş", WAVES, 0xFFDC2626, 0xFFFF7A1A, 0xFFFF4D3D),
        ThemeDef("yesil_tek", "Yeşil Teknoloji", WAVES, 0xFF16A34A, 0xFF4ADE80, 0xFF34D399),
        ThemeDef("altin_isik", "Altın Işık", WAVES, 0xFFF59E0B, 0xFFFDE68A, 0xFFF7B548),
        ThemeDef("buz_mavisi", "Buz Mavisi", SMOKE, 0xFF0EA5E9, 0xFFBAE6FD, 0xFF7DD3FC),
        ThemeDef("uzay", "Uzay Teması", SPACE, 0xFF6D28D9, 0xFFEC4899, 0xFFA78BFA),
        ThemeDef("gece_ormani", "Gece Ormanı", FOREST, 0xFF1E3A8A, 0xFFCBD5E1, 0xFF93C5FD),
        ThemeDef("matrix", "Matrix", MATRIX, 0xFF16A34A, 0xFF86EFAC, 0xFF22C55E),
        ThemeDef("gun_batimi", "Gün Batımı", WAVES, 0xFFFB7185, 0xFFFBBF24, 0xFFFB923C),
        ThemeDef("okyanus", "Okyanus", SMOKE, 0xFF0369A1, 0xFF2DD4BF, 0xFF2DD4BF),
        ThemeDef("neon_pembe", "Neon Pembe", WAVES, 0xFFDB2777, 0xFF22D3EE, 0xFFF472B6),
    )
    fun byId(id: String) = ALL.firstOrNull { it.id == id } ?: ALL.first()
}

/** Tema arka plani (Canvas ile canli cizilir). */
@Composable
fun ThemeFx(theme: ThemeDef, modifier: Modifier, speed: Float = 1f, intensity: Float = 1f, live: Boolean = true) {
    val inf = rememberInfiniteTransition(label = "tfx")
    val tt by inf.animateFloat(0f, 1000f, infiniteRepeatable(tween((1_000_000 / speed.coerceIn(0.3f, 3f)).toInt(), easing = LinearEasing)), label = "t")
    val t = if (live) tt else 3f
    val seeds = remember(theme.id) { List(90) { floatArrayOf(Random.nextFloat(), Random.nextFloat(), Random.nextFloat(), Random.nextFloat()) } }
    val ca = Color(theme.a); val cb = Color(theme.b)
    Canvas(modifier) {
        drawRect(Color.Black)
        when (theme.kind) {
            Themes.WAVES -> waves(t, ca, cb, seeds, intensity)
            Themes.SMOKE -> smoke(t, ca, cb, seeds, intensity)
            Themes.SPACE -> space(t, ca, cb, seeds, intensity)
            Themes.FOREST -> forest(t, ca, cb, seeds, intensity)
            else -> matrix(t, ca, cb, seeds, intensity)
        }
    }
}

private fun DrawScope.waves(t: Float, a: Color, b: Color, seeds: List<FloatArray>, k: Float) {
    val w = size.width; val h = size.height
    drawRect(Brush.radialGradient(listOf(a.copy(alpha = 0.18f * k), Color.Transparent), Offset(w * 0.5f, h * 0.55f), w * 0.9f))
    for (line in 0 until 7) {
        val p = Path()
        val amp = h * (0.06f + 0.015f * line)
        val y0 = h * (0.5f + 0.03f * (line - 3))
        val ph = t * (0.8f + 0.1f * line) + line
        var x = 0f
        p.moveTo(0f, y0 + amp * sin(ph))
        while (x <= w) { x += w / 60f; p.lineTo(x, y0 + amp * sin(x / w * 2f * PI.toFloat() * 1.3f + ph) * sin(ph * 0.3f + x / w * 3f)) }
        val col = if (line % 2 == 0) a else b
        drawPath(p, col.copy(alpha = 0.10f * k), style = Stroke(10f))
        drawPath(p, col.copy(alpha = 0.55f * k), style = Stroke(2.2f))
    }
    seeds.take(40).forEach { (x0, y0, s, ph) ->
        val tw = 0.5f + 0.5f * sin(t * (2f + 3f * s) + ph * 6f)
        drawCircle(Color.White.copy(alpha = 0.7f * tw * k), 1.2f + 2f * s, Offset(w * x0, h * (0.3f + 0.45f * y0)))
    }
}

private fun DrawScope.smoke(t: Float, a: Color, b: Color, seeds: List<FloatArray>, k: Float) {
    val w = size.width; val h = size.height
    seeds.take(16).forEachIndexed { i, (x0, y0, s, ph) ->
        val x = w * (x0 + 0.12f * sin(t * 0.35f * (0.5f + s) + ph * 6f))
        val y = h * (y0 + 0.08f * cos(t * 0.3f * (0.5f + s) + ph * 5f))
        val r = w * (0.25f + 0.25f * s)
        drawCircle(Brush.radialGradient(listOf((if (i % 2 == 0) a else b).copy(alpha = 0.22f * k), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
    }
    seeds.drop(40).take(30).forEach { (x0, y0, s, ph) ->
        val y = h * ((y0 - t * 0.02f * (0.5f + s)) % 1f + 1f) % h
        drawCircle(Color.White.copy(alpha = 0.35f * k), 1f + 1.5f * s, Offset(w * x0, y))
    }
}

private fun DrawScope.space(t: Float, a: Color, b: Color, seeds: List<FloatArray>, k: Float) {
    val w = size.width; val h = size.height
    drawCircle(Brush.radialGradient(listOf(a.copy(alpha = 0.45f * k), Color.Transparent), Offset(w * 0.3f, h * 0.35f), w * 0.6f), w * 0.6f, Offset(w * 0.3f, h * 0.35f))
    drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.30f * k), Color.Transparent), Offset(w * 0.75f, h * 0.65f), w * 0.5f), w * 0.5f, Offset(w * 0.75f, h * 0.65f))
    seeds.forEach { (x0, y0, s, ph) ->
        val tw = 0.4f + 0.6f * (0.5f + 0.5f * sin(t * (1f + 2f * s) + ph * 6f))
        drawCircle(Color.White.copy(alpha = tw * k), 0.8f + 1.8f * s, Offset(w * x0, h * y0))
    }
    val pc = Offset(w * 0.62f, h * 0.48f); val pr = w * 0.22f
    drawCircle(Brush.radialGradient(listOf(Color(0xFF8B5CF6), Color(0xFF2E1065), Color.Black), Offset(pc.x - pr * 0.4f, pc.y - pr * 0.4f), pr * 1.6f), pr, pc)
    drawCircle(a.copy(alpha = 0.6f * k), pr * (1.02f + 0.01f * sin(t)), pc, style = Stroke(3f))
}

private fun DrawScope.forest(t: Float, a: Color, b: Color, seeds: List<FloatArray>, k: Float) {
    val w = size.width; val h = size.height
    drawRect(Brush.verticalGradient(listOf(Color(0xFF0B1730), Color(0xFF111827), Color.Black)))
    val moon = Offset(w * 0.5f, h * 0.32f)
    drawCircle(Brush.radialGradient(listOf(b.copy(alpha = 0.35f * k), Color.Transparent), moon, w * 0.45f), w * 0.45f, moon)
    drawCircle(Color(0xFFE2E8F0), w * 0.13f, moon)
    seeds.take(30).forEach { (x0, y0, s, ph) -> drawCircle(Color.White.copy(alpha = 0.3f + 0.5f * (0.5f + 0.5f * sin(t * 2 + ph * 6))), 1f + s, Offset(w * x0, h * 0.25f * y0)) }
    for (row in 0 until 2) {
        val base = h * (0.68f + 0.08f * row)
        val col = if (row == 0) Color(0xFF0B1220) else Color.Black
        var x = -20f; var i = 0
        while (x < w + 40) {
            val th = h * (0.14f + 0.08f * seeds[(i + row * 7) % seeds.size][2]); val tw = w * 0.09f
            val p = Path().apply { moveTo(x, base); lineTo(x + tw / 2, base - th); lineTo(x + tw, base); close() }
            drawPath(p, col); x += tw * 0.7f; i++
        }
        drawRect(col, Offset(0f, base), androidx.compose.ui.geometry.Size(w, h - base))
    }
    seeds.drop(50).take(18).forEach { (x0, y0, s, ph) ->
        val x = w * (x0 + 0.03f * sin(t * (0.8f + s) + ph * 6)); val y = h * (0.55f + 0.35f * y0 + 0.02f * cos(t + ph * 4))
        val g = 0.5f + 0.5f * sin(t * 3f * (0.5f + s) + ph * 6)
        drawCircle(Color(0xFFFDE68A).copy(alpha = g * k), 2.2f, Offset(x, y))
        drawCircle(Color(0xFFFDE68A).copy(alpha = 0.25f * g * k), 8f, Offset(x, y))
    }
}

private fun DrawScope.matrix(t: Float, a: Color, b: Color, seeds: List<FloatArray>, k: Float) {
    val w = size.width; val h = size.height
    val cols = 26; val cw = w / cols; val ch = cw * 1.1f
    for (c in 0 until cols) {
        val s = seeds[c % seeds.size]
        val speed = 0.6f + s[2]
        val head = ((t * speed * 0.18f + s[0]) % 1f) * (h + 20 * ch)
        for (j in 0 until 18) {
            val y = head - j * ch
            if (y < -ch || y > h) continue
            val al = (1f - j / 18f) * k
            val col = if (j == 0) b else a
            // karakter yerine kucuk dikdortgen bloklar (yazi tipi gerektirmez)
            val bits = ((c * 31 + j * 17 + (t * 6).toInt()) % 5)
            drawRect(col.copy(alpha = al), Offset(c * cw + cw * 0.25f, y), androidx.compose.ui.geometry.Size(cw * (0.25f + 0.1f * bits), ch * 0.6f))
        }
    }
}

/** Tema & Profil ekrani (gorseldeki tasarim): hareketli tema kartlari, arka plan ve animasyon ayarlari, profil karti. */
@Composable
fun ThemeStudio(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val s = app.settings
    val tick by s.changes.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    val current = remember(tick) { Themes.byId(s.themeId) }
    val accent = Color(current.accent)
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        ThemeFx(current, Modifier.fillMaxSize(), s.animSpeed, 0.35f, s.livePreview)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp)) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(46.dp).border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape).clip(CircleShape).clickable { nav.back() }, contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(buildAnnotatedString { withStyle(SpanStyle(color = Color.White)) { append("Tema & ") }; withStyle(SpanStyle(color = accent)) { append("Profil") } },
                        fontSize = 26.sp, fontWeight = FontWeight.Black)
                    Text("Kişiselleştir, tarzını yansıt", color = Color(0xFFCBD5E1), fontSize = 12.sp)
                }
                Row(Modifier.border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(22.dp)).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.AutoAwesome, null, tint = accent, modifier = Modifier.size(16.dp))
                    Text(" Canlı", color = Color.White, fontSize = 12.sp)
                    Switch(remember(tick) { s.livePreview }, { s.livePreview = it }, Modifier.padding(start = 4.dp).height(24.dp),
                        colors = SwitchDefaults.colors(checkedTrackColor = accent, checkedThumbColor = Color.White))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                listOf(Icons.Outlined.Palette to "Temalar", Icons.Outlined.Image to "Arka Planlar", Icons.Outlined.PlayArrow to "Animasyonlar").forEachIndexed { i, (ic, l) ->
                    StudioTab(ic, l, tab == i, accent, Modifier.weight(1f)) { tab = i }
                }
            }
            when (tab) {
                0 -> Themes.ALL.chunked(3).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(vertical = 5.dp)) {
                        row.forEach { th ->
                            val sel = th.id == current.id
                            Box(Modifier.weight(1f).aspectRatio(1.05f).clip(RoundedCornerShape(16.dp))
                                .border(if (sel) 2.5.dp else 1.2.dp, Color(th.accent).copy(alpha = if (sel) 1f else 0.6f), RoundedCornerShape(16.dp))
                                .clickable { s.themeId = th.id; s.accent = th.accent }) {
                                ThemeFx(th, Modifier.fillMaxSize(), s.animSpeed, 1f, s.livePreview)
                                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xCC0B0F1A)).padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                    Text(th.name, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                                }
                                Box(Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                    .background(if (sel) Color(th.accent) else Color.Transparent, CircleShape), contentAlignment = Alignment.Center) {
                                    if (sel) Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                        repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
                1 -> BackgroundTab(vm, accent)
                else -> AnimationTab(vm, accent)
            }
            Spacer(Modifier.height(14.dp))
            ProfileCard(vm, accent, nav)
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun StudioTab(icon: ImageVector, label: String, sel: Boolean, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.height(48.dp).clip(RoundedCornerShape(24.dp)).background(if (sel) accent.copy(alpha = 0.18f) else Color(0xCC0B0F1A))
        .border(if (sel) 2.dp else 1.dp, if (sel) accent else Color.White.copy(alpha = 0.25f), RoundedCornerShape(24.dp)).clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
        Text(" $label", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun BackgroundTab(vm: MainViewModel, accent: Color) {
    val s = vm.app.settings
    val ctx = LocalContext.current
    val tick by s.changes.collectAsState()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching { ctx.contentResolver.openInputStream(uri)?.use { i -> File(ctx.filesDir, "bg.jpg").outputStream().use { o -> i.copyTo(o) } } }
        s.backgroundMode = "image"
    }
    Column(Modifier.background(Color(0xCC0B0F1A), RoundedCornerShape(18.dp)).border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf("theme" to "Hareketli tema arka planı", "black" to "Sade siyah", "image" to "Kendi resmim").forEach { (id, l) ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { if (id == "image") pick.launch("image/*") else s.backgroundMode = id }.padding(8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(20.dp).border(2.dp, accent, CircleShape).background(if (remember(tick) { s.backgroundMode } == id) accent else Color.Transparent, CircleShape))
                Text("  $l", color = Color.White, fontSize = 15.sp)
            }
        }
        Text("Arka plan koyuluğu", color = Color.White)
        GoldSlider(remember(tick) { s.backgroundDim }, { s.backgroundDim = it }, Modifier.fillMaxWidth(), 0f..0.9f)
    }
}

@Composable
private fun AnimationTab(vm: MainViewModel, accent: Color) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    Column(Modifier.background(Color(0xCC0B0F1A), RoundedCornerShape(18.dp)).border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Animasyon hızı", color = Color.White)
        GoldSlider(remember(tick) { s.animSpeed }, { s.animSpeed = it }, Modifier.fillMaxWidth(), 0.3f..2.5f)
        Text("Arka plan parlaklığı", color = Color.White)
        GoldSlider(remember(tick) { s.animIntensity }, { s.animIntensity = it }, Modifier.fillMaxWidth(), 0.2f..1f)
        SwitchLine("Karakter nefes animasyonu", remember(tick) { s.breathe }) { s.breathe = it }
        SwitchLine("Dönen HUD halkası", remember(tick) { s.hudRing }) { s.hudRing = it }
        SwitchLine("Karakter değişim patlama efekti", remember(tick) { s.highQuality }) { s.highQuality = it }
    }
}

@Composable
private fun ProfileCard(vm: MainViewModel, accent: Color, nav: Nav) {
    val app = vm.app
    val chip by app.chips.active.collectAsState()
    val lic by app.license.status.collectAsState()
    val st by app.trackers.state.collectAsState()
    val progKilo = remember(chip.id) { (com.erhanyaman.sari.data.Progress.list(app, "sporcu") + com.erhanyaman.sari.data.Progress.list(app, "diyetisyen")).filter { "kilo" in it.values }.maxByOrNull { it.time }?.values?.get("kilo") }
    val kilo = if (st.currentKg > 0) st.currentKg else progKilo
    val streak = st.streak()
    val pct = st.progress
    val member = when { app.passes.fullPremium() -> "VIP Üye"; lic.valid && lic.plan == "sinirsiz" -> "VIP Üye"; lic.valid -> "Pro Üye"; else -> "Ücretsiz Üye" }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Brush.verticalGradient(listOf(Color(0xE60A1424), Color(0xF0050A14))))
        .border(1.6.dp, Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.3f))), RoundedCornerShape(26.dp)).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(contentAlignment = Alignment.Center) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Waveform(0.6f, accent, Modifier.size(70.dp, 36.dp), bars = 9)
                Spacer(Modifier.width(12.dp))
                Portrait(chip, Modifier.size(110.dp).border(3.dp, Color(chip.color), CircleShape))
                Spacer(Modifier.width(12.dp))
                Waveform(0.6f, accent, Modifier.size(70.dp, 36.dp), bars = 9)
            }
            if (member.startsWith("VIP") || member.startsWith("Pro")) Text("👑 ${member.substringBefore(' ')}", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-40).dp).background(Color(0xFFFBBF24), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Text("EROAİ", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
        Text("👑 $member", color = Color(0xFFE2E8F0), fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat(Icons.Outlined.FitnessCenter, accent, kilo?.let { "${"%.1f".format(it)} kg" } ?: "0 kg", "Mevcut Kilo", Modifier.weight(1f))
            Stat(Icons.Outlined.LocalFireDepartment, Color(0xFFFB923C), if (st.targetKg > 0) "${"%.1f".format(st.targetKg)} kg" else "—", "Hedef Kilo", Modifier.weight(1f))
            Stat(Icons.Outlined.EmojiEvents, Color(0xFFFBBF24), "$streak Gün", "Spor Serisi", Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth()) {
            Text("Hedef İlerleme", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("%${(pct * 100).toInt()}", color = Color.White, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator({ pct }, Modifier.fillMaxWidth().padding(vertical = 8.dp).height(10.dp).clip(RoundedCornerShape(5.dp)), color = accent, trackColor = Color(0xFF1E293B))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            CardButton(Icons.AutoMirrored.Outlined.TrendingUp, "Gelişim Grafiği", accent, Modifier.weight(1f)) { nav.go("page:chart") }
            CardButton(Icons.Outlined.Flag, "Hedeflerim", accent, Modifier.weight(1f)) { nav.go("page:progress") }
        }
    }
}

@Composable
private fun Stat(icon: ImageVector, tint: Color, value: String, label: String, modifier: Modifier) {
    Row(modifier.clip(RoundedCornerShape(16.dp)).background(Color(0xCC0B1220)).border(1.dp, tint.copy(alpha = 0.5f), RoundedCornerShape(16.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(24.dp))
        Column(Modifier.padding(start = 6.dp)) {
            Text(value, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, maxLines = 1)
            Text(label, color = Color(0xFF94A3B8), fontSize = 10.sp, maxLines = 1)
        }
    }
}

@Composable
private fun CardButton(icon: ImageVector, label: String, accent: Color, modifier: Modifier, onClick: () -> Unit) {
    Row(modifier.height(52.dp).clip(RoundedCornerShape(26.dp)).border(1.5.dp, accent, RoundedCornerShape(26.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = accent, modifier = Modifier.size(22.dp))
        Text(" $label", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, modifier = Modifier.weight(1f), maxLines = 1)
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White)
    }
}

/** Ana ekran arka plani: secilen tema, sade siyah veya kendi resmi. */
@Composable
fun HomeBackground(vm: MainViewModel, modifier: Modifier) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    val mode = remember(tick) { s.backgroundMode }
    val ctx = LocalContext.current
    Box(modifier) {
        when (mode) {
            "black" -> Box(Modifier.fillMaxSize().background(Color.Black))
            "image" -> {
                val bmp = remember(tick) { runCatching { BitmapFactory.decodeFile(File(ctx.filesDir, "bg.jpg").absolutePath)?.asImageBitmap() }.getOrNull() }
                if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) else Box(Modifier.fillMaxSize().background(Color.Black))
            }
            else -> ThemeFx(Themes.byId(s.themeId), Modifier.fillMaxSize(), s.animSpeed, s.animIntensity * 0.55f, true)
        }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = remember(tick) { s.backgroundDim })))
    }
}
