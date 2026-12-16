package com.erhanyaman.sari.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.data.StoreConfig
import com.erhanyaman.sari.data.Weather
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val WaGreen = Color(0xFF25D366)

/** Destek sohbeti dugmesi (yesil konusma balonu + telefon); yoneticinin numarasina WhatsApp'tan yazar. */
@Composable
fun SupportChatButton(neon: Color, onClick: () -> Unit) {
    Box(Modifier.size(46.dp).background(Color(0x99040A14), CircleShape).border(1.4.dp, WaGreen, CircleShape).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(26.dp)) {
            val w = size.width
            val c = Offset(w * 0.52f, w * 0.48f)
            drawCircle(WaGreen, w * 0.40f, c, style = Stroke(w * 0.085f))
            val tail = Path().apply { moveTo(w * 0.22f, w * 0.70f); lineTo(w * 0.10f, w * 0.94f); lineTo(w * 0.38f, w * 0.84f); close() }
            drawPath(tail, WaGreen)
            // telefon ahizesi
            drawRoundRect(WaGreen, Offset(w * 0.36f, w * 0.30f), Size(w * 0.11f, w * 0.17f), CornerRadius(w * 0.05f))
            drawRoundRect(WaGreen, Offset(w * 0.56f, w * 0.52f), Size(w * 0.17f, w * 0.11f), CornerRadius(w * 0.05f))
            drawLine(WaGreen, Offset(w * 0.42f, w * 0.44f), Offset(w * 0.60f, w * 0.58f), w * 0.07f)
        }
    }
}

fun openWhatsApp(ctx: android.content.Context, number: String, text: String) {
    val link = StoreConfig.waLink(number, text)
    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Araclar: hava durumu (canli), mac sonuclari (yakinda), tam yetki. */
@Composable
fun ToolsHub(vm: MainViewModel, nav: Nav) {
    Screen("Araçlar", nav) {
        NeonRow({ IconGlyph(Icons.Outlined.Cloud) }, "Hava Durumu", "Bulunduğun yerin anlık havası ve uyarılar") { nav.go("page:weather") }
        NeonRow({ IconGlyph(Icons.Outlined.SportsSoccer) }, "Maç Sonuçları", "Canlı skorlar, favori maçlar, gol bildirimi") { nav.go("page:matches") }
        NeonRow({ IconGlyph(Icons.Outlined.Radio) }, "ERO FM Radyo", "Ruh haline göre canlı radyo") { nav.go("page:radio") }
        NeonRow({ IconGlyph(Icons.Outlined.Bolt) }, "Tam Yetki", "Tüm izinleri tek seferde ver") { nav.go("page:wizard") }
        NeonRow({ IconGlyph(Icons.Outlined.WorkspacePremium) }, "Premium Satın Al", "Haftalık, aylık, yıllık paketler") { nav.go("page:store") }
    }
}

@Composable
fun WeatherPage(vm: MainViewModel) {
    val app = vm.app
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<Weather.Result?>(null) }
    var loading by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    fun load() { loading = true; scope.launch { state = Weather.fetch(app); loading = false } }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++; load() }
    LaunchedEffect(Unit) { load() }
    val hasPerm = remember(tick) { Weather.hasPermission(ctx) }

    if (!hasPerm) Panel {
        Body("Konum izni gerekli")
        Hint("Hava durumunu bulunduğun yere göre alabilmem için konum iznine ihtiyacım var. Konumun yalnızca hava durumu için kullanılır.")
        OutlineButton("Konum iznini ver") { perm.launch(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION)) }
    }
    when (val s = state) {
        null -> Box(Modifier.fillMaxWidth().padding(30.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Gold) }
        is Weather.Result.Err -> Panel { Body("Hava durumu alınamadı"); Hint(s.msg); OutlineButton("Tekrar dene") { load() } }
        is Weather.Result.Ok -> {
            val r = s.r
            Panel {
                Text(r.place, color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Weather.emoji(r.now.code), fontSize = 54.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("${r.now.temp.roundToInt()}°C", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Black)
                        Text(Weather.codeText(r.now.code).replaceFirstChar { it.uppercase() }, color = Color.White, fontSize = 16.sp)
                    }
                }
                Hint("Hissedilen ${r.now.feels.roundToInt()}°C · Nem %${r.now.humidity} · Rüzgâr ${r.now.wind.roundToInt()} km/s")
            }
            val alerts = r.alerts
            if (alerts.isNotEmpty()) Column(Modifier.fillMaxWidth().background(Color(0x33E5243B), RoundedCornerShape(18.dp)).border(1.5.dp, Color(0xFFE5243B), RoundedCornerShape(18.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                alerts.forEach { Text("⚠️ ${it.title}", color = Color(0xFFFF6B7A), fontWeight = FontWeight.Bold); Text(it.detail, color = Color.White, fontSize = 14.sp) }
            } else Hint("Önümüzdeki 12 saatte tehlikeli hava beklenmiyor.")
            Panel {
                Body("Önümüzdeki saatler")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    r.hours.take(12).filterIndexed { i, _ -> i % 2 == 0 }.forEach { h ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(h.time.substringAfter('T').take(5), color = TextDim, fontSize = 11.sp)
                            Text(Weather.emoji(h.code), fontSize = 20.sp)
                            Text("${h.temp.roundToInt()}°", color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
            Panel {
                Body("7 günlük tahmin")
                r.days.forEachIndexed { i, d ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(Weather.dayLabel(d.date, i), color = Color.White, modifier = Modifier.weight(1f))
                        Text(Weather.emoji(d.code), fontSize = 18.sp)
                        Text(if (d.pop >= 20) "  %${d.pop}" else "", color = Color(0xFF38BDF8), fontSize = 12.sp, modifier = Modifier.width(44.dp))
                        Text("${d.min.roundToInt()}° / ${d.max.roundToInt()}°", color = Color.White, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
    var t by remember { mutableIntStateOf(0) }
    Panel {
        Body("Uyarılar")
        key(t) {
            ToggleRow("Tehlikeli hava bildirimi (fırtına, sağanak, kar, aşırı sıcak, don)", app.settings.weatherAlerts) { app.settings.weatherAlerts = it; t++ }
            ToggleRow("Uygulama açıkken uyarıyı sesle de söyle", app.settings.weatherVoice) { app.settings.weatherVoice = it; t++ }
        }
        Hint("Hava saatte bir kontrol edilir; aynı uyarı aynı gün bir kez gelir. Veriler Open-Meteo'dan alınır.")
        if (!loading) OutlineButton("Yenile") { load() }
    }
}

private val SGold = Color(0xFFFBBF24)
private val SBlue = Color(0xFF008CFF)
private val SCyan = Color(0xFF00D9FF)

@Composable
fun StorePage(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val ctx = LocalContext.current
    val tick by app.settings.changes.collectAsState()
    LaunchedEffect(Unit) { runCatching { app.feed.syncStore() } }
    val cfg = remember(tick) { StoreConfig.parse(app.settings.storeConfig) }
    val premium = remember(tick) { Themes.premium(app) }
    PinnedCampaign(app)
    val free by com.erhanyaman.sari.license.FreeMode.state.collectAsState()
    if (free.active()) Text(
            "🎉 Şu an Premium herkese ücretsiz" + (if (free.until > 0) " — " + java.text.SimpleDateFormat("d MMMM HH:mm", java.util.Locale("tr")).format(java.util.Date(free.until)) + "'e kadar." else "."),
            color = Color(0xFF6BE38A), fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
    // --- Kahraman alani
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
        .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF3B2A06), Color(0xFF0A1A33), Color(0xFF041127))))
        .border(1.6.dp, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(SGold, SCyan)), RoundedCornerShape(24.dp)).padding(18.dp)) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(56.dp).background(SGold.copy(alpha = 0.18f), CircleShape).border(1.5.dp, SGold, CircleShape), contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(Icons.Outlined.WorkspacePremium, null, tint = SGold, modifier = Modifier.size(32.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("EROAİ Premium", color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp)
                    Text(if (premium) "✓ Premium üyeliğin aktif" else "Tüm karakterler, temalar ve özellikler", color = if (premium) Color(0xFF6BE38A) else SCyan, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(14.dp))
            listOf(
                Icons.Outlined.RecordVoiceOver to "Tüm Premium karakterler (Doktor, Avukat, Falcı, Furkan, ERO FM…)",
                Icons.Outlined.Palette to "24 hareketli tema ve özel arka planlar",
                Icons.Outlined.Radio to "ERO FM: ruh haline göre canlı radyo",
                Icons.Outlined.AutoStories to "DEDE'den karakter sesli uzun hikâyeler",
                Icons.Outlined.SportsSoccer to "Favori maçlarda canlı gol bildirimi",
                Icons.Outlined.AutoAwesome to "Özel efektler ve giriş animasyonları",
            ).forEach { (ic, t) ->
                Row(Modifier.padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(ic, null, tint = SCyan, modifier = Modifier.size(20.dp))
                    Text(t, color = Color(0xFFDCE8F7), fontSize = 14.sp, modifier = Modifier.padding(start = 10.dp))
                }
            }
        }
    }
    // --- Paketler
    fun price(p: StoreConfig.Plan) = p.price.filter { it.isDigit() }.toIntOrNull()
    val monthly = cfg.plans.firstOrNull { it.id.contains("ay") || it.name.contains("Aylık", true) }?.let { price(it) }
    cfg.plans.forEach { p ->
        val popular = p.id.contains("ay") || p.name.contains("Aylık", true)
        val yearly = p.id.contains("yil") || p.name.contains("Yıllık", true)
        val saving = if (yearly && monthly != null) price(p)?.let { y -> (100 - y * 100 / (monthly * 12)).takeIf { it in 1..90 } } else null
        val icon = when { yearly -> Icons.Outlined.EmojiEvents; popular -> Icons.Outlined.CalendarMonth; else -> Icons.Outlined.DateRange }
        Box(Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(top = if (popular || saving != null) 10.dp else 0.dp).clip(RoundedCornerShape(22.dp))
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0B2140), Color(0xFF071629))))
                .border(if (popular) 2.dp else 1.2.dp, if (popular) SGold else SBlue.copy(alpha = 0.7f), RoundedCornerShape(22.dp)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(SBlue.copy(alpha = 0.18f), RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.Icon(icon, null, tint = if (popular) SGold else SCyan, modifier = Modifier.size(26.dp))
                    }
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text(p.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        if (p.desc.isNotBlank()) Text(p.desc, color = TextDim, fontSize = 12.sp, lineHeight = 15.sp)
                    }
                    Text(p.price, color = SGold, fontWeight = FontWeight.Black, fontSize = 22.sp)
                }
                if (cfg.whatsapp.isNotBlank()) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                    .background(androidx.compose.ui.graphics.Brush.horizontalGradient(if (popular) listOf(Color(0xFFF59E0B), SGold) else listOf(SBlue, SCyan)))
                    .clickable { openWhatsApp(ctx, cfg.whatsapp, StoreConfig.buyText(p, app.settings.installId)) }.padding(12.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.Icon(Icons.Outlined.ShoppingCart, null, tint = if (popular) Color.Black else Color.White, modifier = Modifier.size(20.dp))
                    Text("  Satın al", color = if (popular) Color.Black else Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
            if (popular || saving != null) Text(if (popular) "⭐ EN POPÜLER" else "💰 %$saving TASARRUF", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.align(Alignment.TopCenter).background(if (popular) SGold else Color(0xFF22E36B), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 3.dp))
        }
    }
    if (cfg.whatsapp.isBlank()) Hint("Satın alma hattı henüz eklenmedi. Kısa süre içinde burada olacak.")
    if (cfg.note.isNotBlank()) Hint(cfg.note)
    // --- Guven ve anahtar
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(Icons.Outlined.Lock to "Güvenli", Icons.Outlined.Bolt to "Anında aktif", Icons.Outlined.SupportAgent to "WhatsApp destek").forEach { (ic, t) ->
            Column(Modifier.weight(1f).background(Color(0xFF071629), RoundedCornerShape(14.dp)).border(1.dp, SBlue.copy(alpha = 0.4f), RoundedCornerShape(14.dp)).padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                androidx.compose.material3.Icon(ic, null, tint = SCyan, modifier = Modifier.size(22.dp)); Text(t, color = Color.White, fontSize = 11.sp)
            }
        }
    }
    Column(Modifier.fillMaxWidth().background(Color(0xFF071629), RoundedCornerShape(18.dp)).border(1.dp, SBlue.copy(alpha = 0.5f), RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("🔑 Anahtarın geldi mi?", color = Color.White, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cihaz kimliğin: ${app.settings.installId}", color = TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text("Kopyala", color = SCyan, fontSize = 13.sp, modifier = Modifier.clickable {
                (ctx.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager).setPrimaryClip(android.content.ClipData.newPlainText("EROAİ", app.settings.installId))
            }.padding(6.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Lisans gir", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).background(SBlue, RoundedCornerShape(12.dp)).clickable { nav.go("page:license") }.padding(10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text("Promosyon kodu", color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f).border(1.dp, SCyan, RoundedCornerShape(12.dp)).clickable { nav.go("page:promo") }.padding(10.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}


/** Sabit kampanya mesaji (Magaza ve mesaj kutusunun en ustunde). Yonetici metni Magaza ayarlarindan degistirir. */
@Composable
fun PinnedCampaign(app: com.erhanyaman.sari.SariApp) {
    val ctx = LocalContext.current
    val tick by app.settings.changes.collectAsState()
    val cfg = remember(tick) { StoreConfig.parse(app.settings.storeConfig) }
    if (cfg.pinTitle.isBlank()) return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF3B2A06), Color(0xFF0B2140))))
        .border(1.5.dp, SGold, RoundedCornerShape(18.dp)).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("📌", fontSize = 16.sp); Text(" " + cfg.pinTitle, color = SGold, fontWeight = FontWeight.Black, fontSize = 16.sp)
        }
        Text(cfg.pinBody, color = Color.White, fontSize = 14.sp, lineHeight = 19.sp)
        if (cfg.whatsapp.isNotBlank()) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WaGreen)
            .clickable { openWhatsApp(ctx, cfg.whatsapp, "Merhaba, EROAİ hakkındaki görüşüm: \n\n(Ekran görüntülerini ekliyorum.) Cihaz kimliğim: ${app.settings.installId}") }.padding(10.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Text("WhatsApp'tan gönder", color = Color.White, fontWeight = FontWeight.Bold)
        }
    }
}
