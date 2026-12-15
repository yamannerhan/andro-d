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

@Composable
fun StorePage(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val ctx = LocalContext.current
    val tick by app.settings.changes.collectAsState()
    LaunchedEffect(Unit) { runCatching { app.feed.syncStore() } }
    val cfg = remember(tick) { StoreConfig.parse(app.settings.storeConfig) }
    Panel {
        Text("👑 EROAİ Premium", color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
        Hint("Tüm Premium karakterler, uzman modları ve gelişmiş özellikler. Paketini seç; satın alma talebin WhatsApp'tan iletilir, ödemeden sonra lisans anahtarın gönderilir.")
    }
    cfg.plans.forEach { p ->
        Column(Modifier.fillMaxWidth().neon(Gold, 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                Text(p.price, color = Gold, fontWeight = FontWeight.Black, fontSize = 22.sp)
            }
            if (p.desc.isNotBlank()) Hint(p.desc)
            if (cfg.whatsapp.isNotBlank()) Box(Modifier.fillMaxWidth().background(WaGreen, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp))
                .clickable { openWhatsApp(ctx, cfg.whatsapp, StoreConfig.buyText(p, app.settings.installId)) }.padding(12.dp), contentAlignment = Alignment.Center) {
                Text("Satın al · WhatsApp", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
    if (cfg.whatsapp.isBlank()) Hint("Satın alma hattı henüz eklenmedi. Kısa süre içinde burada olacak.")
    if (cfg.note.isNotBlank()) Hint(cfg.note)
    Panel {
        Body("Anahtarın geldi mi?")
        Hint("Cihaz kimliğin: ${app.settings.installId}")
        OutlineButton("Lisans anahtarını gir") { nav.go("page:license") }
        OutlineButton("Promosyon kodu gir") { nav.go("page:promo") }
    }
}
