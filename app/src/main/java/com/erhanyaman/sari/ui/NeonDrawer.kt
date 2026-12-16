package com.erhanyaman.sari.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val NBlue = Color(0xFF008CFF)
private val NCyan = Color(0xFF00D9FF)
private val NBg = Color(0xFF020817)
private val NCard = Color(0xFF071629)
private val NGold = Color(0xFFFBBF24)
private val NRed = Color(0xFFFF3B4E)

private data class Sub(val label: String, val icon: ImageVector, val go: () -> Unit)
private data class Cat(val title: String, val icon: ImageVector, val subs: List<Sub>)

/**
 * Premium mavi neon hamburger menu: ust profil, Ana Sayfa, 5 acilir kategori (biri acilinca digeri kapanir),
 * kompakt alt satirlar ve ekranin altina sabit Tema / Profil / Cikis alani. Tum baglantilar mevcut sayfalara gider.
 */
@Composable
fun NeonDrawer(vm: MainViewModel, nav: Nav, activity: com.erhanyaman.sari.MainActivity, close: () -> Unit) {
    val app = vm.app
    val chip by app.chips.active.collectAsState()
    fun go(r: String) { close(); nav.go(r) }
    fun expert(id: String, msg: String) { close(); if (vm.openExpert(id, msg)) nav.go("chat") }
    val cats = remember {
        listOf(
            Cat("Sohbet & Yapay Zekâ", Icons.Outlined.ChatBubbleOutline, listOf(
                Sub("Sohbet", Icons.Outlined.Forum) { go("chat") }, Sub("Ses Profilleri", Icons.Outlined.Mic) { go("profiles") },
                Sub("Uzmanlar", Icons.Outlined.Groups) { go("experts") }, Sub("Yapay Zekâ Bağlantıları", Icons.Outlined.Memory) { go("connections") })),
            Cat("Yaşam & Sağlık", Icons.Outlined.MonitorHeart, listOf(
                Sub("Spor & Diyet", Icons.Outlined.FitnessCenter) { go("sport") }, Sub("Sağlık", Icons.Outlined.HealthAndSafety) { go("health") },
                Sub("İlerleme Takibi", Icons.Outlined.Insights) { go("page:progress") })),
            Cat("Eğitim & Gelişim", Icons.Outlined.School, listOf(
                Sub("Eğitim", Icons.Outlined.MenuBook) { go("edu") },
                Sub("Kurslar", Icons.Outlined.CastForEducation) { expert("ogretmen", "Bana uygun bir kurs programı hazırlar mısın? Önce hangi konuyu öğrenmek istediğimi ve seviyemi sor.") },
                Sub("Bilgi Kaynakları", Icons.Outlined.TravelExplore) { go("tool:research") })),
            Cat("Eğlence & Medya", Icons.Outlined.SportsEsports, listOf(
                Sub("ERO FM Radyo", Icons.Outlined.Radio) { go("page:radio") }, Sub("ERO FM Müzik", Icons.Outlined.LibraryMusic) { go("page:music") }, Sub("Maç Sonuçları", Icons.Outlined.SportsSoccer) { go("page:matches") },
                Sub("Eğlence", Icons.Outlined.Celebration) { go("fun") },
                Sub("Oyun", Icons.Outlined.Extension) { expert("cocuk", "Benimle bir oyun oynar mısın? Kelime oyunu, bilmece ya da tahmin oyunu olabilir.") })),
            Cat("Araçlar & Kontrol", Icons.Outlined.Handyman, listOf(
                Sub("Araçlar", Icons.Outlined.Build) { go("tools") }, Sub("Telefon Kontrolü", Icons.Outlined.PhoneAndroid) { go("page:phone") },
                Sub("Otomasyon", Icons.Outlined.AutoMode) { go("page:auto") }, Sub("Beyin Yedeği", Icons.Outlined.CloudSync) { go("page:backup") }, Sub("Mesajlar ve Aramalar", Icons.Outlined.Call) { go("page:phonelog") })),
        )
    }
    var open by rememberSaveable { mutableIntStateOf(-1) }
    val shape = RoundedCornerShape(topEnd = 26.dp, bottomEnd = 26.dp)
    ModalDrawerSheet(drawerContainerColor = Color.Transparent, modifier = Modifier.widthIn(max = 330.dp).fillMaxWidth(0.86f)) {
        Column(Modifier.fillMaxHeight().background(Brush.verticalGradient(listOf(Color(0xFF041127), NBg, NBg)), shape)
            .border(1.5.dp, Brush.verticalGradient(listOf(NBlue, NCyan.copy(alpha = 0.5f), NBlue)), shape).statusBarsPadding().navigationBarsPadding()) {
            // --- Ust profil alani
            Row(Modifier.padding(start = 14.dp, end = 14.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Portrait(chip, Modifier.size(64.dp).shadow(14.dp, CircleShape, spotColor = Color(chip.color)).border(2.dp, Color(chip.color), CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Crown(NGold, Modifier.padding(start = 46.dp).size(24.dp, 14.dp))
                    BrandTitle(26.sp, NCyan)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("◆ ", color = NBlue, fontSize = 11.sp)
                        Text(chip.name, color = NCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(" · ${chip.title}", color = Color.White, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                TurkishFlag(Modifier.align(Alignment.Top).padding(top = 4.dp).size(30.dp, 20.dp))
            }
            NeonDivider(Modifier.padding(vertical = 10.dp))
            // --- Kaydirilabilir icerik (alt sabit alanin arkasinda kalmaz)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                // Ana Sayfa
                Row(Modifier.fillMaxWidth().shadow(14.dp, RoundedCornerShape(14.dp), spotColor = NBlue, ambientColor = NBlue)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF0B3A78), Color(0xFF0A2A57))), RoundedCornerShape(14.dp))
                    .border(1.6.dp, NBlue, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)).clickable { close(); nav.home() }
                    .padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.Home, null, tint = NCyan, modifier = Modifier.size(24.dp))
                    Text("Ana Sayfa", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).padding(start = 14.dp))
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = NCyan, modifier = Modifier.size(24.dp))
                }
                cats.forEachIndexed { i, c -> CategoryCard(c, open == i) { open = if (open == i) -1 else i } }
                NeonDivider(Modifier.padding(vertical = 4.dp))
                CompactRow(Icons.Outlined.WorkspacePremium, "Premium Satın Al", NGold, NGold) { go("page:store") }
                CompactRow(Icons.Outlined.CardGiftcard, "Promosyon Kodu") { go("page:promo") }
                CompactRow(Icons.Outlined.BookmarkBorder, "Hatırlatıcı") { go("page:auto") }
                CompactRow(Icons.Outlined.Settings, "Ayarlar") { go("settings") }
                Spacer(Modifier.height(6.dp))
            }
            // --- Sabit alt kontrol alani
            Row(Modifier.padding(12.dp).fillMaxWidth().background(NCard, RoundedCornerShape(18.dp)).border(1.2.dp, NBlue.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                .padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                BottomKey(Icons.Outlined.DarkMode, "Tema", NCyan, Modifier.weight(1f)) { go("theme") }
                Box(Modifier.width(1.dp).height(34.dp).background(NBlue.copy(alpha = 0.4f)))
                BottomKey(Icons.Outlined.Person, "Profil", NCyan, Modifier.weight(1f)) { go("page:profile") }
                Box(Modifier.width(1.dp).height(34.dp).background(NBlue.copy(alpha = 0.4f)))
                BottomKey(Icons.Outlined.PowerSettingsNew, "Çıkış", NRed, Modifier.weight(1f)) {
                    close()
                    app.voice.stop(sound = false); app.radio.stop(); app.clips.stop(); app.ambience.stop()
                    activity.finishAndRemoveTask()
                }
            }
        }
    }
}

@Composable
private fun NeonDivider(modifier: Modifier) =
    Box(modifier.fillMaxWidth().padding(horizontal = 30.dp).height(2.dp).background(Brush.horizontalGradient(listOf(Color.Transparent, NBlue, NCyan, NBlue, Color.Transparent))))

@Composable
private fun CategoryCard(c: Cat, expanded: Boolean, onToggle: () -> Unit) {
    val rot by animateFloatAsState(if (expanded) 180f else 0f, tween(250), label = "r")
    Column(Modifier.fillMaxWidth().background(NCard, RoundedCornerShape(14.dp))
        .border(if (expanded) 1.6.dp else 1.dp, if (expanded) NBlue else NBlue.copy(alpha = 0.35f), RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))) {
        Row(Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(c.icon, null, tint = NCyan, modifier = Modifier.size(24.dp))
            Text(c.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f).padding(start = 14.dp))
            Icon(Icons.Filled.KeyboardArrowDown, null, tint = NCyan, modifier = Modifier.size(24.dp).rotate(rot))
        }
        AnimatedVisibility(expanded, enter = expandVertically(tween(260)) + fadeIn(tween(260)), exit = shrinkVertically(tween(220)) + fadeOut(tween(180))) {
            Column(Modifier.padding(start = 14.dp, end = 10.dp, bottom = 8.dp)) {
                c.subs.forEach { s ->
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = s.go).padding(horizontal = 8.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(6.dp).background(NBlue, CircleShape))
                        Icon(s.icon, null, tint = NCyan.copy(alpha = 0.85f), modifier = Modifier.padding(start = 10.dp).size(19.dp))
                        Text(s.label, color = Color(0xFFDCE8F7), fontSize = 14.sp, modifier = Modifier.weight(1f).padding(start = 10.dp))
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = NBlue, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactRow(icon: ImageVector, label: String, tint: Color = NCyan, text: Color = Color.White, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().background(NCard, RoundedCornerShape(12.dp)).border(1.dp, (if (tint == NGold) NGold else NBlue).copy(alpha = 0.35f), RoundedCornerShape(12.dp))
        .clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(21.dp))
        Text(label, color = text, fontSize = 15.sp, fontWeight = if (tint == NGold) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f).padding(start = 14.dp))
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = tint, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun BottomKey(icon: ImageVector, label: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(34.dp).border(1.4.dp, tint, CircleShape).background(tint.copy(alpha = 0.10f), CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = tint, modifier = Modifier.size(19.dp))
        }
        Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 3.dp))
    }
}

/** Kucuk Turk bayragi (olculer resmi orana yakin: hilal ve yildiz). */
@Composable
fun TurkishFlag(modifier: Modifier) {
    androidx.compose.foundation.Canvas(modifier.shadow(6.dp, RoundedCornerShape(3.dp), spotColor = Color(0xFFE30A17)).clip(RoundedCornerShape(3.dp))) {
        val w = size.width; val h = size.height
        drawRect(Color(0xFFE30A17))
        val cx = w * 0.36f; val cy = h / 2
        drawCircle(Color.White, h * 0.25f, androidx.compose.ui.geometry.Offset(cx, cy))
        drawCircle(Color(0xFFE30A17), h * 0.20f, androidx.compose.ui.geometry.Offset(cx + h * 0.0625f, cy))
        val sx = cx + h * 0.333f; val r1 = h * 0.125f; val r2 = r1 * 0.38f
        val p = androidx.compose.ui.graphics.Path()
        for (i in 0 until 10) { // bir ucu hilale (sola) bakan bes koseli yildiz
            val ang = Math.toRadians(180.0 + i * 36.0)
            val rr = if (i % 2 == 0) r1 else r2
            val x = sx + (rr * kotlin.math.cos(ang)).toFloat(); val y = cy + (rr * kotlin.math.sin(ang)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close(); drawPath(p, Color.White)
    }
}
