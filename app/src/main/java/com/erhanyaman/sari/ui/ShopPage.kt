package com.erhanyaman.sari.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.shop.Costumes.background
import com.erhanyaman.sari.shop.Costumes.costume
import com.erhanyaman.sari.shop.Level
import com.erhanyaman.sari.shop.Shop
import kotlin.math.cos
import kotlin.math.sin

private val SBg = Color(0xFF071629)
private val SBlue = Color(0xFF008CFF)
private val SCyan = Color(0xFF00D9FF)

/** Nadirlige gore RGB renkli isim: Mitik gokkusagi gibi akar. */
@Composable
fun RarityName(text: String, r: Shop.Rarity, size: Int = 15) {
    val tr = rememberInfiniteTransition(label = "rn")
    val sh by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "s")
    val brush = if (r == Shop.Rarity.MITIK) Brush.linearGradient(
        listOf(Color(0xFFFF3B30), Color(0xFFFFCC00), Color(0xFF34C759), Color(0xFF00E5FF), Color(0xFF5856D6), Color(0xFFFF2D92), Color(0xFFFF3B30)),
        start = Offset(-300f + sh * 600f, 0f), end = Offset(sh * 600f, 0f))
    else Brush.horizontalGradient(listOf(Color(r.color), Color(r.color2)))
    Text(text, style = TextStyle(brush = brush, fontSize = size.sp, fontWeight = FontWeight.Black))
}

@Composable
fun ShopPage(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val chips by app.chips.chips.collectAsState()
    val active by app.chips.active.collectAsState()
    val wallet by Shop.wallet.collectAsState()
    val equipped by Shop.equipped.collectAsState()
    val xp by Level.xp.collectAsState()
    var chipId by remember { mutableStateOf(active.id) }
    val chip = chips.firstOrNull { it.id == chipId } ?: active
    var tab by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf<Shop.Item?>(null) }
    var chest by remember { mutableStateOf<Shop.Chest?>(null) }
    var result by remember { mutableStateOf<Shop.Result?>(null) }
    LaunchedEffect(Unit) { runCatching { Shop.sync(app) } }
    val tr = rememberInfiniteTransition(label = "shop")
    val t by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(6000, easing = LinearEasing)), label = "t")

    // --- Ust: cuzdan + seviye
    Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF0A2A6B), Color(0xFF3A1C71))), RoundedCornerShape(20.dp))
        .border(1.dp, SCyan.copy(alpha = 0.6f), RoundedCornerShape(20.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Cüzdanım", color = TextDim, fontSize = 12.sp)
            Text("💎 ${wallet.balance}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
        }
        val lvl = Level.levelOf(xp); val from = Level.need(lvl); val to = Level.need(lvl + 1)
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Seviye $lvl · ", color = Color.White, fontWeight = FontWeight.Bold)
                RarityName(Level.title(lvl), when { lvl >= 50 -> Shop.Rarity.MITIK; lvl >= 30 -> Shop.Rarity.EFSANE; lvl >= 15 -> Shop.Rarity.DESTANSI; else -> Shop.Rarity.NADIR }, 14)
            }
            Box(Modifier.padding(top = 6.dp).width(130.dp).height(8.dp).clip(RoundedCornerShape(4.dp)).background(Color(0x33FFFFFF))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(((xp - from).toFloat() / (to - from).coerceAtLeast(1)).coerceIn(0f, 1f)).background(Brush.horizontalGradient(listOf(SCyan, Color(0xFFB45CFF)))))
            }
            Text("$xp / $to XP", color = TextDim, fontSize = 11.sp)
        }
    }

    // --- Karakter secimi + canli onizleme
    Row(Modifier.fillMaxWidth().padding(top = 12.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        chips.filter { !it.general || it.id == "erhan" }.forEach { c ->
            val sel = c.id == chip.id
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { chipId = c.id }) {
                Portrait(c, Modifier.size(52.dp).border(if (sel) 3.dp else 1.dp, if (sel) SCyan else Color(0x44FFFFFF), CircleShape), CircleShape)
                Text(c.name, color = if (sel) SCyan else TextDim, fontSize = 10.sp)
            }
        }
    }
    Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(190.dp).clip(RoundedCornerShape(22.dp)).border(1.dp, SBlue.copy(alpha = 0.6f), RoundedCornerShape(22.dp))
        .drawBehind { val bg = equipped[chip.id]?.get(Shop.Kind.ARKA)?.let { Shop.item(it) }; if (bg != null) background(bg.look, t, Color(chip.color)) else drawRect(Brush.radialGradient(listOf(Color(chip.color).copy(alpha = 0.35f), Color(0xFF040A14)))) },
        contentAlignment = Alignment.Center) {
        Portrait(chip, Modifier.size(140.dp), CircleShape)
        Text(chip.name, color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp, modifier = Modifier.align(Alignment.BottomCenter).padding(6.dp).background(Color(0x99000000), RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
    }

    // --- Sekmeler
    val tabs = listOf("👕 Kostüm", "🌌 Arka Plan", "🔊 Giriş Sesi", "🎁 Sandık", "🧑‍🎤 Karakterler", "💎 Elmas")
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        tabs.forEachIndexed { i, s ->
            Text(s, color = if (i == tab) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(16.dp)).background(if (i == tab) SCyan else Color(0x22008CFF)).clickable { tab = i }.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
    when (tab) {
        0, 1, 2 -> {
            val kind = listOf(Shop.Kind.KOSTUM, Shop.Kind.ARKA, Shop.Kind.SES)[tab]
            val cur = equipped[chip.id]?.get(kind)
            if (cur != null) TextButton(onClick = { Shop.unequip(chip.id, kind) }) { Text("Çıkar (varsayılana dön)", color = TextDim) }
            Shop.itemsFor(chip.id, kind).sortedBy { it.rarity.ordinal * 100000 + it.price }.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(bottom = 10.dp)) {
                    row.forEach { it -> ItemCard(it, chip, wallet.owns(chip.id, it.id), cur == it.id, t, Modifier.weight(1f)) {
                        when {
                            cur == it.id -> Unit
                            wallet.owns(chip.id, it.id) -> Shop.equip(chip.id, it)
                            else -> confirm = it
                        }
                        if (kind == Shop.Kind.SES && wallet.owns(chip.id, it.id)) com.erhanyaman.sari.shop.Costumes.entrySound(it.look)?.let { p -> app.sfx.playPcm24(p, app.settings.introVolume) }
                    } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        3 -> {
            Text("Sandıktan ${chip.name} için henüz sahip olmadığın rastgele bir eşya çıkar. Olasılıklar açıkça yazılıdır.", color = TextDim, fontSize = 12.sp)
            Shop.CHESTS.forEach { c ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF1B0F3A), Color(0xFF0A2A6B))))
                    .border(1.dp, Color(0xFFB45CFF).copy(alpha = 0.6f), RoundedCornerShape(18.dp)).clickable { chest = c }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(c.emoji, fontSize = 40.sp)
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        RarityName(c.name, c.odds.keys.maxBy { it.ordinal }, 16)
                        Text(c.odds.entries.joinToString(" · ") { "${it.key.title} %${it.value}" }, color = TextDim, fontSize = 11.sp)
                    }
                    Text("💎 ${c.price}", color = Color.White, fontWeight = FontWeight.Black)
                }
            }
        }
        4 -> {
            Text("Yeni karakterler yolda! Şu an satın alınamaz.", color = TextDim, fontSize = 12.sp)
            Shop.SOON.forEach { s ->
                Row(Modifier.fillMaxWidth().padding(top = 10.dp).clip(RoundedCornerShape(18.dp)).background(Color(s.color).copy(alpha = 0.14f))
                    .border(1.dp, Color(s.color).copy(alpha = 0.7f), RoundedCornerShape(18.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(60.dp).background(Brush.radialGradient(listOf(Color(s.color), Color(0xFF040A14))), CircleShape), contentAlignment = Alignment.Center) { Text(s.emoji, fontSize = 30.sp) }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        RarityName(s.name, Shop.Rarity.MITIK, 17)
                        Text(s.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(s.desc, color = TextDim, fontSize = 12.sp)
                    }
                    Text("ÇOK\nYAKINDA", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black, textAlign = TextAlign.Center,
                        modifier = Modifier.background(Color(0xFFFFC107), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
        }
        5 -> {
            val cfg = remember { com.erhanyaman.sari.data.StoreConfig.parse(app.settings.storeConfig) }
            Text("Elmasları yalnızca yönetici yükler. Paket seç, WhatsApp'tan yaz; ödemeden sonra elmaslar birkaç dakika içinde cüzdanına gelir. Uygulama içinde gerçek para alınmaz.", color = TextDim, fontSize = 12.sp)
            Text("Cihaz kimliğin: ${app.settings.installId}", color = SCyan, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
            Shop.packs(app).forEach { p ->
                Row(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(18.dp)).background(Brush.horizontalGradient(listOf(Color(0xFF00334E), Color(0xFF0A2A6B))))
                    .border(1.dp, SCyan.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .clickable { if (cfg.whatsapp.isNotBlank()) openWhatsApp(app, cfg.whatsapp, "Merhaba, ${p.elmas} elmas (${p.price}) almak istiyorum. Cihaz kimliğim: ${app.settings.installId}") }
                    .padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("💎", fontSize = 30.sp)
                    Column(Modifier.weight(1f).padding(start = 10.dp)) {
                        Text("${p.elmas} Elmas", color = Color.White, fontWeight = FontWeight.Black, fontSize = 18.sp)
                        if (p.badge.isNotBlank()) Text(p.badge, color = Color(0xFFFFC107), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(p.price, color = Color.Black, fontWeight = FontWeight.Black, modifier = Modifier.background(SCyan, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 6.dp))
                }
            }
            Text("Seviye atladıkça da ödül elması kazanırsın (seviye × 10 💎).", color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
        }
    }

    confirm?.let { it ->
        AlertDialog(onDismissRequest = { confirm = null }, containerColor = SBg,
            title = { RarityName(it.name, it.rarity, 18) },
            text = { Text("${chip.name} için ${it.kind.title.lowercase()} · ${it.rarity.title}\n${it.desc}\n\nFiyat: 💎 ${it.price} (bakiyen: ${wallet.balance})", color = Color.White) },
            confirmButton = { TextButton(onClick = { result = Shop.buy(app, chip.id, it); confirm = null }) { Text("Satın al", color = SCyan) } },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Vazgeç", color = TextDim) } })
    }
    chest?.let { c ->
        AlertDialog(onDismissRequest = { chest = null }, containerColor = SBg,
            title = { RarityName(c.name, c.odds.keys.maxBy { it.ordinal }, 18) },
            text = { Text("${chip.name} için aç? Fiyat: 💎 ${c.price} (bakiyen: ${wallet.balance})", color = Color.White) },
            confirmButton = { TextButton(onClick = { result = Shop.openChest(app, chip.id, c); chest = null }) { Text("Aç", color = SCyan) } },
            dismissButton = { TextButton(onClick = { chest = null }) { Text("Vazgeç", color = TextDim) } })
    }
    result?.let { r ->
        AlertDialog(onDismissRequest = { result = null }, containerColor = SBg,
            title = { Text(if (r is Shop.Result.Ok) "🎉 Tebrikler!" else "Olmadı", color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (r is Shop.Result.Ok && r.item != null) {
                        Text(r.item.emoji, fontSize = 54.sp)
                        RarityName(r.item.name, r.item.rarity, 20)
                    }
                    Text(when (r) { is Shop.Result.Ok -> r.msg; is Shop.Result.Fail -> r.msg }, color = Color.White, textAlign = TextAlign.Center)
                }
            },
            confirmButton = { TextButton(onClick = { result = null }) { Text("Tamam", color = SCyan) } })
    }
}

@Composable
private fun ItemCard(it: Shop.Item, chip: com.erhanyaman.sari.live.Chip, owned: Boolean, worn: Boolean, t: Float, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(18.dp)).background(Brush.verticalGradient(listOf(Color(it.rarity.color).copy(alpha = 0.22f), Color(0xFF060E1C))))
        .border(if (worn) 2.dp else 1.dp, if (worn) SCyan else Color(it.rarity.color).copy(alpha = 0.7f), RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(86.dp).clip(RoundedCornerShape(14.dp)).drawBehind {
            if (it.kind == Shop.Kind.ARKA) background(it.look, t, Color(chip.color)) else drawRect(Brush.radialGradient(listOf(Color(chip.color).copy(alpha = 0.5f), Color(0xFF040A14))))
        }, contentAlignment = Alignment.Center) {
            if (it.kind == Shop.Kind.KOSTUM) Box(Modifier.size(74.dp).clip(CircleShape).background(Color(0xFF0A0506))) {
                Portrait(chip, Modifier.fillMaxSize(), CircleShape, withCostume = false)
                Canvas(Modifier.fillMaxSize()) { costume(it.look, t, Color(chip.color)) }
            } else if (it.kind == Shop.Kind.SES) Text(it.emoji, fontSize = 40.sp)
        }
        Spacer(Modifier.height(6.dp))
        RarityName(it.name, it.rarity, 13)
        Text(it.rarity.title, color = Color(it.rarity.color), fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Text(when { worn -> "✓ Takılı"; owned -> "Tak"; else -> "💎 ${it.price}" }, color = if (owned) SCyan else Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp,
            modifier = Modifier.padding(top = 4.dp))
    }
}

/** Seviye atlama: tum ekranda patlama efekti ve buyuk yazi. */
@Composable
fun LevelUpOverlay() {
    val lv by Level.levelUp.collectAsState()
    val level = lv ?: return
    val a = remember(level) { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(level) { a.animateTo(1f, tween(2600)); Level.levelUp.value = null }
    val p = a.value
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center; val r = size.minDimension * 0.6f * p
            for (i in 0 until 48) {
                val ang = i / 48f * 6.2832f; val d = r * (0.6f + 0.4f * ((i * 37) % 10) / 10f)
                drawCircle(Color.hsv((i * 30f + p * 360f) % 360f, 0.8f, 1f).copy(alpha = (1f - p).coerceIn(0f, 1f)), 6f + 6f * (1 - p), Offset(c.x + cos(ang) * d, c.y + sin(ang) * d))
            }
            drawCircle(Brush.radialGradient(listOf(Color(0x8800E5FF), Color.Transparent), c, size.minDimension * 0.5f), size.minDimension * 0.5f * (0.5f + p), c, alpha = (1f - p))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.background(Color(0xCC040A14), RoundedCornerShape(24.dp)).padding(24.dp)) {
            Text("⬆️ SEVİYE ATLADIN!", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
            RarityName("Seviye $level", Shop.Rarity.MITIK, 40)
            Text("Ödül: 💎 ${level * 10}", color = Color(0xFFFFC107), fontWeight = FontWeight.Bold)
        }
    }
}
