package com.erhanyaman.erhanadmin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Premium mavi neon yonetici temasi
private val Gold = Color(0xFF00D9FF)        // vurgu (turkuaz)
private val Blue = Color(0xFF008CFF)        // ana renk (elektrik mavisi)
private val RealGold = Color(0xFFFBBF24)    // premium
private val Red = Color(0xFFFF3B4E)
private val Card = Color(0xFF071629)
private val Bg = Color(0xFF020817)
private val Dim = Color(0xFF8FA3BF)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Ekran goruntusu alinabilir (yonetici istegi). Gizli anahtar alanlari yine maskeli gosterilir.
        val admin = Admin(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Blue, secondary = Gold, background = Bg, surface = Card, onPrimary = Color.White)) {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                    var unlocked by remember { mutableStateOf(false) }
                    if (!unlocked) Lock(admin) { unlocked = true } else Home(admin)
                }
            }
        }
    }
}

@Composable
private fun Field(v: String, label: String, on: (String) -> Unit, secret: Boolean = false, number: Boolean = false, lines: Int = 1) =
    OutlinedTextField(v, on, label = { Text(label) }, modifier = Modifier.fillMaxWidth(), singleLine = lines == 1, minLines = lines,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text))

@Composable
private fun Box2(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF0A1E3A), Card)), RoundedCornerShape(18.dp))
        .border(1.dp, androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Blue.copy(alpha = 0.8f), Gold.copy(alpha = 0.45f))), RoundedCornerShape(18.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<String>, sel: Int, on: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, o ->
            Text(o, color = if (i == sel) Color.Black else Color.White, fontSize = 13.sp,
                modifier = Modifier.background(if (i == sel) Gold else Color(0xFF0E2340), RoundedCornerShape(12.dp)).clickable { on(i) }.padding(horizontal = 10.dp, vertical = 7.dp))
        }
    }
}

private fun copy(ctx: Context, t: String) = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("EROAİ", t))
private fun share(ctx: Context, t: String) = ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Paylaş"))

@Composable
private fun Lock(admin: Admin, onOk: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val first = !admin.hasPin
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("EROAİ", color = Red, fontSize = 34.sp, fontWeight = FontWeight.Black)
        Text("YÖNETİCİ", color = Gold, fontSize = 18.sp, letterSpacing = 6.sp)
        Spacer(Modifier.height(24.dp))
        Text(if (first) "Bu uygulama için bir PIN belirle (en az 6 hane)." else "PIN'ini gir.", color = Color.White)
        Spacer(Modifier.height(10.dp))
        Field(pin, "PIN", { pin = it.filter { c -> c.isDigit() }.take(12) }, secret = true, number = true)
        if (first) Field(pin2, "PIN tekrar", { pin2 = it.filter { c -> c.isDigit() }.take(12) }, secret = true, number = true)
        Spacer(Modifier.height(12.dp))
        Button(onClick = {
            when {
                first && pin.length < 6 -> msg = "PIN en az 6 hane olmalı."
                first && pin != pin2 -> msg = "PIN'ler aynı değil."
                first -> { admin.setPin(pin); onOk() }
                admin.checkPin(pin) -> onOk()
                else -> { msg = "PIN yanlış."; pin = "" }
            }
        }) { Text(if (first) "Kaydet ve aç" else "Aç") }
        if (msg.isNotBlank()) Text(msg, color = Red, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
private fun UpdateBanner() {
    val ctx = LocalContext.current
    val up = remember { SelfUpdate(ctx) }
    var rel by remember { mutableStateOf<SelfUpdate.Release?>(null) }
    var state by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val prefs = remember { ctx.getSharedPreferences("admin_update", android.content.Context.MODE_PRIVATE) }
    var skipped by remember { mutableIntStateOf(prefs.getInt("skip", 0)) }
    // Acilista ve sonra her 2 dakikada bir yeni surum kontrolu (uygulama acik kalsa da guncelleme gorunur)
    LaunchedEffect(Unit) { while (true) { runCatching { up.latest() }.getOrNull()?.let { rel = it }; kotlinx.coroutines.delay(120_000) } }
    val r = rel ?: return
    if (r.versionCode <= skipped && state.isBlank()) {
        Text("Yeni sürüm ${r.version} hazır · Güncellemek için dokun", color = Dim, fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 16.dp).clickable { skipped = 0 })
        return
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp).background(Color(0xFF0A1E3A), RoundedCornerShape(14.dp)).border(1.dp, Gold, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text("Yeni sürüm: ${r.version}", color = Gold, fontWeight = FontWeight.Bold)
        if (r.notes.isNotBlank()) Text(r.notes, color = Dim, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(enabled = state != "indiriliyor", onClick = {
                if (!up.canInstall()) { up.openInstallPermission(); state = "İzin verip tekrar bas."; return@Button }
                state = "indiriliyor"
                scope.launch { up.download(r).onSuccess { state = ""; up.install(it) }.onFailure { state = it.message ?: "Hata" } }
            }) { Text(if (state == "indiriliyor") "İndiriliyor…" else "Güncelle") }
            Spacer(Modifier.width(8.dp))
            if (state != "indiriliyor") OutlinedButton(onClick = { prefs.edit().putInt("skip", r.versionCode).apply(); skipped = r.versionCode }) { Text("Sonra") }
            if (state.isNotBlank() && state != "indiriliyor") Text("  $state", color = Red, fontSize = 12.sp)
        }
    }
}

@Composable
private fun Home(admin: Admin) {
    val settingsTab = 8
    var tab by remember { mutableIntStateOf(0) }
    val tabs = listOf("🔑 Kod", "📱 Cihazlar", "🔔 Bildirim", "🎭 Karakter", "🔊 Sesler", "🛒 Mağaza", "🎄 Mod", "📋 Kayıt", "⚙ Ayarlar")
    Column(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF051733), Bg, Bg))).systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ERO", color = Color.White, fontWeight = FontWeight.Black, fontSize = 24.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            Text("Aİ", color = Gold, fontWeight = FontWeight.Black, fontSize = 24.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
            Text("  Yönetim Paneli", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            Text("v${BuildConfig.VERSION_NAME}", color = Dim, fontSize = 11.sp, modifier = Modifier.border(1.dp, Blue.copy(alpha = 0.6f), RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 3.dp))
        }
        Box(Modifier.fillMaxWidth().padding(horizontal = 40.dp).height(2.dp).background(androidx.compose.ui.graphics.Brush.horizontalGradient(listOf(Color.Transparent, Blue, Gold, Blue, Color.Transparent))))
        UpdateBanner()
        Dashboard(admin)
        ScrollableTabRow(tab, containerColor = Color.Transparent, contentColor = Gold, edgePadding = 8.dp, divider = {}) {
            tabs.forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t, fontSize = 13.sp, maxLines = 1, fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal) }) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Imza anahtari yalnizca kod uretmek ve bildirim gondermek icin gerekir; diger sekmeler onsuz calisir
            if ((tab == 0 || tab == 2) && !admin.hasKey) Text("Bu sekme için bir kerelik imza anahtarı gerekir: ⚙ Ayarlar > \"Anahtar dosyası seç\" ile EROAI-gizli-dosyalar.zip ya da mobil_ozel_anahtar.txt dosyasını seç.", color = Red)
            when (tab) {
                0 -> CodeTab(admin)
                1 -> DevicesTab(admin)
                2 -> MessageTab(admin)
                3 -> CharacterTab(admin)
                4 -> SoundsTab(admin)
                5 -> StoreTab(admin)
                6 -> SeasonTab(admin)
                7 -> RecordsTab(admin)
                else -> SettingsTab(admin)
            }
        }
    }
}

/** Coklu secim: "Tumu" veya bir/birkac karakter. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CharacterPicker(all: Boolean, selected: Set<String>, onAll: () -> Unit, onToggle: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text((if (all) "✓ " else "") + "Tüm karakterler", color = if (all) Color.Black else Color.White, fontSize = 13.sp,
            modifier = Modifier.background(if (all) Gold else Color(0xFF0E2340), RoundedCornerShape(12.dp)).clickable { onAll() }.padding(horizontal = 10.dp, vertical = 7.dp))
        Crypto.CHIPS.drop(1).forEachIndexed { i, id ->
            val on = !all && id in selected
            Text((if (on) "✓ " else "") + Crypto.CHIP_NAMES[i + 1], color = if (on) Color.Black else Color.White, fontSize = 13.sp,
                modifier = Modifier.background(if (on) Gold else Color(0xFF0E2340), RoundedCornerShape(12.dp)).clickable { onToggle(id) }.padding(horizontal = 10.dp, vertical = 7.dp))
        }
    }
}

@Composable
private fun CodeTab(admin: Admin) {
    var kind by remember { mutableIntStateOf(0) } // 0 promosyon, 1 anahtar, 2 masaustu seri
    var all by remember { mutableStateOf(true) }
    val sel = remember { mutableStateListOf<String>() }
    var unit by remember { mutableIntStateOf(2) }
    var amount by remember { mutableStateOf("1") }
    var plan by remember { mutableIntStateOf(1) }
    var code by remember { mutableStateOf(Crypto.randomCode()) }
    var expires by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + 30L * 86_400_000L))) }
    var note by remember { mutableStateOf("") }
    var device by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var made by remember { mutableStateOf<Admin.Issued?>(null) }
    val scope = rememberCoroutineScope()
    val unitWord = listOf("", "saat", "gün", "hafta", "ay", "yıl")
    FreeModeBox(admin)
    Box2 {
        Text("Ne üretilsin?", color = Gold, fontWeight = FontWeight.Bold)
        Chips(listOf("Promosyon kodu", "Lisans anahtarı", "Masaüstü seri (SARI)"), kind) { kind = it; made = null; msg = "" }
        Text(when (kind) {
            0 -> "Kısa, akılda kalır bir kod (ör. ERHAN-7KQ2PX). Birden çok kişi kullanabilir. Kod depoya açık yazılmaz; kullanıcı girince otomatik doğrulanır ve açılır."
            1 -> "Tek kişilik uzun anahtar (ERHN-…). Seçtiğin karakterleri seçtiğin süre boyunca açar; süre kullanıcı girdiği anda başlar."
            else -> "Masaüstü SARI ile birebir uyumlu seri anahtar; tüm premium karakterleri açar." + if (admin.keyKind.contains("yönetici")) " (Not: yönetici anahtarıyla üretilen seri yalnızca telefonda çalışır.)" else ""
        }, color = Dim, fontSize = 13.sp)
    }
    if (kind != 2) Box2 {
        Text("Hangi karakterler açılsın?", color = Gold, fontWeight = FontWeight.Bold)
        CharacterPicker(all, sel.toSet(), onAll = { all = true; sel.clear() }) { id -> all = false; if (id in sel) sel.remove(id) else sel.add(id); if (sel.isEmpty()) all = true; if (id == "uzman" && id in sel) unit = 6 }
        Text("Not: \"Tüm karakterler\" UZMAN ve DELİ'yi açmaz. DELİ yalnızca ayrıca seçilince açılır; UZMAN ayrıca seçilip Sınırsız verilirse açılır.", color = Dim, fontSize = 12.sp)
        Text("Süre", color = Gold, fontWeight = FontWeight.Bold)
        Chips(Crypto.UNITS.values.toList(), unit - 1) { unit = it + 1 }
        if (unit != 6) Field(amount, "Kaç ${unitWord[unit]}?", { amount = it.filter { c -> c.isDigit() }.take(4) }, number = true)
    } else Box2 {
        Text("Plan", color = Gold, fontWeight = FontWeight.Bold)
        Chips(listOf("Günlük", "Haftalık", "Yıllık", "Sınırsız"), plan) { plan = it }
    }
    Box2 {
        if (kind == 0) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Field(code, "Promosyon kodu", { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(32) }) }
                TextButton(onClick = { code = Crypto.randomCode() }) { Text("Rastgele") }
            }
            Field(expires, "Kodun son kullanım tarihi (YYYY-AA-GG, boş = süresiz)", { expires = it.take(10) })
        }
        Field(note, if (kind == 0) "Kullanıcıya gösterilecek not" else "Not (kime verildi)", { note = it })
        Field(device, "İsteğe bağlı: kişiye mesajla gönder (cihaz kimliği, ör. ERH-AB12CD)", { device = it.uppercase().take(40) })
        Button(enabled = !busy && (kind != 0 || code.length >= 4), onClick = {
            busy = true; msg = ""; made = null
            scope.launch {
                runCatching {
                    val n = amount.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    val chips = if (all) emptyList() else sel.toList()
                    if (kind != 2 && "uzman" in chips && unit != 6) error("UZMAN yalnızca SINIRSIZ kodla açılır; süreyi Sınırsız seç.")
                    val r = when (kind) {
                        0 -> { if (!admin.hasToken) error("Promosyon kodu için GitHub bağlantısı gerekli. ⚙ Ayarlar > \"GitHub'a bağlan\" ile bir kez bağla."); admin.createPromo(code, admin.createMulti(unit, n, chips, "promo $code", 0), expires, note) }
                        1 -> admin.createMulti(unit, n, chips, note, 365)
                        else -> admin.createSerial(Crypto.PLANS.keys.toList()[plan], note, 365)
                    }
                    if (device.isNotBlank()) {
                        val shown = if (r.code.isNotBlank()) r.code else r.key
                        admin.sendMessage("Sana özel EROAİ kodu 🎁", "${r.label}\nKodun: $shown\nMenü > Promosyon Kodu bölümüne yapıştır.", "", 24 * 30, device)
                    }
                    r
                }.onSuccess { made = it; if (kind == 0) code = Crypto.randomCode() }.onFailure { msg = it.message ?: it.javaClass.simpleName }
                busy = false
            }
        }) { Text(if (busy) "Oluşturuluyor…" else "Üret") }
        if (msg.isNotBlank()) Text("Hata: $msg", color = Red)
    }
    Result(made)
}

/** Serbest mod: PC ve Android icin AYRI AYRI ve gun bazli. Serbestken kimseden lisans istenmez; sure dolunca
 * ya da "Lisans zorunlu" secilince herkesten anahtar istenir. Masaustu ile ayni licenses.json "mode" alani. */
@Composable
private fun FreeModeBox(admin: Admin) {
    var loaded by remember { mutableStateOf(false) }
    var pc by remember { mutableStateOf(Registry.Side(false)) }
    var android by remember { mutableStateOf(Registry.Side(false)) }
    var wa by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        runCatching { admin.mode() }.onSuccess { pc = it.pc; android = it.android; wa = it.whatsapp; loaded = true }.onFailure { loaded = true; msg = it.message ?: "" }
    }
    Box2 {
        Text("🆓 Lisans serbest modu", color = Gold, fontWeight = FontWeight.Bold)
        Text("Serbestken o sürümde kimseden lisans istenmez, herkes sınırsız kullanır. Gün seçersen süre dolunca otomatik olarak lisans istenir. \"Lisans zorunlu\" seçince hemen herkesten anahtar istenir.", color = Dim, fontSize = 12.sp)
        FreeSide("💻 PC (SARI / EROAİ masaüstü)", pc) { pc = it }
        FreeSide("📱 Android (EROAİ uygulaması)", android) { android = it }
        Text("Android'de serbest mod Premium karakterleri ve temaları herkese açar; 💎 Özel ve 🔒 Kilitli karakterler yine kapalı kalır.", color = Dim, fontSize = 12.sp)
        Field(wa, "WhatsApp numarası (lisans istenince gösterilir)", { wa = it.take(20) }, number = true)
        Button(enabled = !busy && loaded, onClick = {
            busy = true; msg = ""
            scope.launch {
                runCatching { admin.setModes(pc, android, wa) }
                    .onSuccess { msg = "✓ Kaydedildi; birkaç dakika içinde tüm kurulumlara yayılır." }
                    .onFailure { msg = it.message ?: "Hata" }
                busy = false
            }
        }) { Text(if (busy) "Kaydediliyor…" else "Kaydet") }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("✓")) Color(0xFF6BE38A) else Red)
    }
}

@Composable
private fun FreeSide(title: String, side: Registry.Side, onChange: (Registry.Side) -> Unit) {
    val day = 86_400_000L
    val opts = listOf(-1 to "🔒 Lisans zorunlu", 0 to "♾ Süresiz serbest", 1 to "1 gün", 2 to "2 gün", 3 to "3 gün", 7 to "7 gün", 30 to "30 gün")
    var custom by remember { mutableStateOf("") }
    val fmt = remember { java.text.SimpleDateFormat("d MMMM HH:mm", java.util.Locale("tr")) }
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp).background(Color(0x22008CFF), RoundedCornerShape(14.dp)).padding(10.dp)) {
        Text(title, color = Color.White, fontWeight = FontWeight.Bold)
        Text(when {
            side.active() && side.until > 0 -> "Şu an: serbest — ${fmt.format(java.util.Date(side.until))}'e kadar, sonra lisans istenir"
            side.active() -> "Şu an: serbest (süresiz)"
            side.serbest -> "Şu an: süre doldu — lisans isteniyor"
            else -> "Şu an: lisans zorunlu"
        }, color = if (side.active()) Color(0xFF6BE38A) else RealGold, fontSize = 12.sp)
        val sel = when { !side.serbest -> 0; side.until <= 0 -> 1; else -> -1 }
        Chips(opts.map { it.second }, sel) { k ->
            val d = opts[k].first
            onChange(when (d) { -1 -> Registry.Side(false); 0 -> Registry.Side(true, 0); else -> Registry.Side(true, System.currentTimeMillis() + d * day) })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(custom, "Özel gün sayısı", { custom = it.filter(Char::isDigit).take(3) }, number = true) }
            TextButton(onClick = { custom.toIntOrNull()?.takeIf { it > 0 }?.let { onChange(Registry.Side(true, System.currentTimeMillis() + it * day)) } }) { Text("Uygula", color = Gold) }
        }
    }
}

@Composable
private fun Result(i: Admin.Issued?) {
    val ctx = LocalContext.current
    i ?: return
    Box2 {
        Text(if (i.warn.isBlank()) "Oluşturuldu ✓" else "Oluşturuldu ✓ (uyarı aşağıda)", color = Color(0xFF6BE38A), fontWeight = FontWeight.Bold)
        if (i.warn.isNotBlank()) Text(i.warn, color = Gold, fontSize = 12.sp)
        Text(i.label, color = Gold)
        if (i.code.isNotBlank()) Text("Promosyon kodu: ${i.code}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(i.key, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        val text = if (i.code.isNotBlank()) i.code else i.key
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { copy(ctx, text) }) { Text("Kopyala") }
            OutlinedButton(onClick = { share(ctx, (if (i.code.isNotBlank()) "EROAİ promosyon kodun: ${i.code}\nUygulamada Menü > Promosyon Kodu bölümüne yaz." else "EROAİ anahtarın:\n${i.key}\nUygulamada Menü > Promosyon Kodu bölümüne yapıştır.")) }) { Text("Paylaş") }
        }
    }
}

@Composable
private fun MessageTab(admin: Admin) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var target by remember { mutableIntStateOf(0) } // 0 herkes, 1 bireysel, 2 karakter kullanicilari
    var chip by remember { mutableIntStateOf(1) }
    var to by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var list by remember { mutableStateOf<List<Registry.MsgRow>>(emptyList()) }
    val scope = rememberCoroutineScope()
    fun reload() = scope.launch { runCatching { admin.messages() }.onSuccess { list = it } }
    LaunchedEffect(Unit) { reload() }
    Box2 {
        Text("Bildirim gönder", color = Gold, fontWeight = FontWeight.Bold)
        Text("Anında gider (GitHub gerekmez). Mesaj senin anahtarınla imzalanır; sahte duyuru kullanıcılara ulaşamaz.", color = Dim, fontSize = 13.sp)
        Text("Kime?", color = Color.White)
        Chips(listOf("Herkese", "Bireysel", "Karakter kullananlara"), target) { target = it }
        if (target == 1) {
            Field(to, "Cihaz kimliği (birden fazlaysa virgülle)", { to = it.uppercase().take(400) })
            var devs by remember { mutableStateOf<List<Admin.Device>>(emptyList()) }
            LaunchedEffect(Unit) { devs = runCatching { admin.devices(admin.usage()) }.getOrDefault(emptyList()) }
            if (devs.isNotEmpty()) Text("Cihaz seç:", color = Dim, fontSize = 12.sp)
            devs.take(30).forEach { d ->
                val on = to.split(',').map { it.trim() }.contains(d.id)
                Text((if (on) "✓ " else "") + (d.label.ifBlank { d.name.ifBlank { "${d.brand} ${d.model}" } }) + " · ${d.id}", color = if (on) Color.Black else Color.White, fontSize = 13.sp,
                    modifier = Modifier.fillMaxWidth().background(if (on) Gold else Color(0xFF0E2340), RoundedCornerShape(10.dp)).clickable {
                        val l = to.split(',').map { it.trim() }.filter { it.isNotBlank() }.toMutableList(); if (on) l.remove(d.id) else l.add(d.id); to = l.joinToString(",")
                    }.padding(horizontal = 10.dp, vertical = 7.dp))
            }
            Text("Kullanıcı kimliğini uygulamada Menü > Promosyon Kodu ekranında görür (ör. ERH-AB12CD).", color = Dim, fontSize = 12.sp)
        }
        if (target == 2) Chips(Crypto.CHIP_NAMES.drop(1), chip - 1) { chip = it + 1 }
        Field(title, "Başlık", { title = it.take(80) })
        Field(body, "Mesaj", { body = it.take(1000) }, lines = 3)
        Button(enabled = !busy && title.isNotBlank() && (target != 1 || to.isNotBlank()), onClick = {
            busy = true; msg = ""
            scope.launch {
                runCatching { admin.sendMessage(title, body, if (target == 2) Crypto.CHIPS[chip] else "", 0, if (target == 1) to else "") }
                    .onSuccess { msg = "Gönderildi ✓"; title = ""; body = ""; reload() }.onFailure { msg = "Hata: " + (it.message ?: it.javaClass.simpleName) }
                busy = false
            }
        }) { Text(if (busy) "Gönderiliyor…" else "Bildirimi gönder") }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("Gönderildi")) Color(0xFF6BE38A) else Red)
    }
    val f = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    if (list.isNotEmpty()) Text("Gönderilenler", color = Gold, fontWeight = FontWeight.Bold)
    list.forEach { m ->
        Box2 {
            Text(m.title, color = Color.White, fontWeight = FontWeight.Bold)
            if (m.body.isNotBlank()) Text(m.body, color = Dim)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.format(Date(m.time)) + when { m.to.isNotBlank() -> " · kişi: ${m.to}"; m.chip.isNotBlank() -> " · ${m.chip}"; else -> " · herkes" }, color = Gold, fontSize = 12.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = { scope.launch { runCatching { admin.deleteMessage(m.id) }; reload() } }) { Text("Sil", color = Red) }
            }
        }
    }
}

private val VOICES = listOf("Achird", "Puck", "Sadachbia", "Zubenelgenubi", "Umbriel", "Iapetus", "Orus", "Charon", "Algenib", "Fenrir", "Alnilam", "Enceladus",
    "Rasalgethi", "Sadaltager", "Algieba", "Schedar", "Leda", "Aoede", "Sulafat", "Achernar", "Vindemiatrix", "Laomedeia", "Zephyr", "Autonoe", "Callirrhoe",
    "Despina", "Erinome", "Kore", "Gacrux", "Pulcherrima")
private val COLORS = listOf(0xFFFF3B30, 0xFFB44DFF, 0xFFF5A623, 0xFF39E75F, 0xFF2F8CFF, 0xFFFF8A1F, 0xFF2EC7FF, 0xFF7B5CFF, 0xFFFF4FA3, 0xFF1ED3B5)

/** Hazir 12 karakter (kullanici uygulamasiyla ayni varsayilanlar). Kisilik/uzmanlik bos birakilirsa varsayilan kalir. */
private val FON_DEFAULT = setOf("dede", "deli", "cocuk")
private val BUILTINS = listOf(
    Registry.CharRow("erhan", "ERHAN", "Ana Asistan", "Achird", 0xFFFF3B30, "", "", false, false, "Ana Asistan"),
    Registry.CharRow("lina", "LİNA", "Dil Eğitmeni", "Leda", 0xFFB44DFF, "", "", false, false, "Dil Eğitmeni"),
    Registry.CharRow("dede", "DEDE", "Bilge Rehber", "Charon", 0xFFF5A623, "", "", false, false, "Bilge Rehber"),
    Registry.CharRow("doktor", "DOKTOR", "Sağlık Uzmanı", "Schedar", 0xFF2EC7FF, "", "", true, false, "Sağlık Uzmanı"),
    Registry.CharRow("diyetisyen", "DİYETİSYEN", "Beslenme Uzmanı", "Sulafat", 0xFF39E75F, "", "", true, false, "Beslenme Uzmanı"),
    Registry.CharRow("sporcu", "SPORCU", "Spor & Antrenman", "Fenrir", 0xFFFF8A1F, "", "", true, false, "Spor & Antrenman"),
    Registry.CharRow("ogretmen", "ÖĞRETMEN", "Eğitim Uzmanı", "Iapetus", 0xFF2F8CFF, "", "", true, false, "Eğitim Uzmanı"),
    Registry.CharRow("avukat", "AVUKAT", "Hukuk Danışmanı", "Alnilam", 0xFFF2B33D, "", "", true, false, "Hukuk Danışmanı"),
    Registry.CharRow("falci", "FALCI", "Rüya & Fal Yorumcusu", "Despina", 0xFFC04BFF, "", "", true, false, "Rüya & Fal Yorumcusu"),
    Registry.CharRow("cocuk", "YARAMAZ ÇOCUK", "Eğlence & Oyun", "Laomedeia", 0xFFFF4D3D, "", "", true, false, "Eğlence & Oyun"),
    Registry.CharRow("teknoloji", "TEKNOLOJİ", "Yazılım & Sistem", "Puck", 0xFF2F9BFF, "", "", true, false, "Yazılım & Sistem"),
    Registry.CharRow("uzman", "UZMAN", "Tüm Alanlar", "Rasalgethi", 0xFF7B5CFF, "", "", true, true, "Tüm Alanlar"),
    Registry.CharRow("furkan", "FURKAN", "İlişki Uzmanı", "Algieba", 0xFFFF1F3D, "", "", true, false, "İlişki Uzmanı"),
    Registry.CharRow("deli", "DELİ", "Çılgın Komedyen", "Puck", 0xFFFF1744, "", "", true, true, "Çılgın Komedyen"),
    Registry.CharRow("fm", "ERO FM", "Radyo DJ'i", "Fenrir", 0xFF2F6BFF, "", "", true, false, "Radyo DJ'i"),
    Registry.CharRow("dayi", "DAYI", "Sokak Komedyeni", "Algenib", 0xFF1E3A8A, "", "", true, false, "Kahkaha • Laf sokma • Dobra"),
)

@Composable
private fun CharacterTab(admin: Admin) {
    var editId by remember { mutableStateOf<String?>(null) } // null: yeni
    var name by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var voice by remember { mutableIntStateOf(0) }
    var color by remember { mutableIntStateOf(0) }
    var persona by remember { mutableStateOf("") }
    var expertise by remember { mutableStateOf("") }
    var access by remember { mutableIntStateOf(1) } // 0 ucretsiz, 1 premium, 2 ozel kodla (yalniz hazirlar icin), 3 kilitli
    var fon by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf<List<Registry.CharRow>>(emptyList()) }
    val scope = rememberCoroutineScope()
    fun reload() = scope.launch { runCatching { admin.characters() }.onSuccess { remote = it }.onFailure { msg = it.message ?: "" } }
    LaunchedEffect(Unit) { reload() }
    val isBuiltin = editId != null && BUILTINS.any { it.id == editId }
    fun load(c: Registry.CharRow) {
        editId = c.id; name = c.name; title = c.title; persona = c.persona; expertise = c.expertise
        voice = VOICES.indexOf(c.voice).coerceAtLeast(0); color = COLORS.indexOf(c.color).let { if (it < 0) 0 else it }
        access = if (c.locked) 3 else if (c.exclusive) 2 else if (c.premium) 1 else 0; msg = ""
        fon = c.fon ?: (c.id in FON_DEFAULT)
    }
    // Liste: hazirlar (yonetici duzenlemeleri uygulanmis) + eklenenler
    val effective = BUILTINS.map { b -> remote.firstOrNull { it.id == b.id }?.let { o -> if (o.status == "removed") b.copy(status = "removed") else b.copy(
        name = o.name.ifBlank { b.name }, title = o.title.ifBlank { b.title }, voice = o.voice.ifBlank { b.voice }, color = if (o.color != 0L) o.color else b.color,
        persona = o.persona, expertise = o.expertise, premium = o.premium, exclusive = o.exclusive, locked = o.locked, fon = o.fon) } ?: b } +
        remote.filter { r -> BUILTINS.none { it.id == r.id } && r.status == "active" }
    Box2 {
        Text(if (editId == null) "Yeni karakter ekle" else "Düzenle: $name", color = Gold, fontWeight = FontWeight.Bold)
        Text("Değişiklikler tüm kullanıcılara birkaç dakika içinde gider. Kullanıcılar karakterleri değiştiremez.", color = Dim, fontSize = 13.sp)
        Field(name, "Adı", { name = it.uppercase().take(14) })
        Field(title, "Unvanı", { title = it.take(40) })
        Text("Ses", color = Color.White); Chips(VOICES, voice) { voice = it }
        Text("Renk", color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            COLORS.forEachIndexed { i, c -> Box(Modifier.size(30.dp).background(Color(c), RoundedCornerShape(15.dp)).border(if (i == color) 3.dp else 0.dp, Color.White, RoundedCornerShape(15.dp)).clickable { color = i }) }
        }
        Field(persona, if (isBuiltin) "Kişiliği (boş = varsayılan kalsın)" else "Kişiliği (nasıl konuşur)", { persona = it.take(800) }, lines = 3)
        Field(expertise, if (isBuiltin) "Uzmanlığı (boş = varsayılan kalsın)" else "Uzmanlık alanı", { expertise = it.take(1000) }, lines = 3)
        Text("Erişim", color = Color.White)
        val opts = if (isBuiltin) listOf(0 to "🆓 Ücretsiz", 1 to "👑 Premium", 2 to "💎 Özel (özel sınırsız kod)", 3 to "🔒 Kilitli (kimse kullanamaz)")
            else listOf(0 to "🆓 Ücretsiz", 1 to "👑 Premium", 3 to "🔒 Kilitli (kimse kullanamaz)")
        Chips(opts.map { it.second }, opts.indexOfFirst { it.first == access }.coerceAtLeast(0)) { access = opts[it].first }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🎶 Fon müziği açabilir", color = Color.White)
                Text("Açıksa bu karakter, Sesler sekmesinden ona verdiğin fon müziklerini çalabilir (DEDE hikâyede otomatik açar).", color = Dim, fontSize = 12.sp)
            }
            Switch(fon, { fon = it })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy && name.length >= 2 && (isBuiltin || persona.isNotBlank()), onClick = {
                busy = true; msg = ""
                scope.launch {
                    runCatching {
                        admin.saveCharacter(Registry.CharRow(editId ?: Registry.idOf(name), name.trim(), title.trim(), VOICES[voice], COLORS[color], persona.trim(), expertise.trim(),
                            premium = access == 1 || access == 2, exclusive = access == 2, subtitle = title.trim(), locked = access == 3, fon = fon))
                    }.onSuccess { msg = "Kaydedildi ✓"; editId = null; name = ""; title = ""; persona = ""; expertise = ""; reload() }.onFailure { msg = "Hata: " + (it.message ?: "") }
                    busy = false
                }
            }) { Text(if (busy) "Kaydediliyor…" else if (editId == null) "Ekle" else "Kaydet") }
            if (editId != null) OutlinedButton(onClick = { editId = null; name = ""; title = ""; persona = ""; expertise = ""; msg = "" }) { Text("Vazgeç") }
        }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("Kaydedildi") || msg.startsWith("Kaldırıldı") || msg.startsWith("Geri")) Color(0xFF6BE38A) else Red)
    }
    Text("Karakterler", color = Gold, fontWeight = FontWeight.Bold)
    effective.forEach { c ->
        val builtin = BUILTINS.any { it.id == c.id }
        val hidden = c.status == "removed"
        Box2 {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(16.dp).background(Color(c.color), RoundedCornerShape(8.dp)))
                Text("  ${c.name} · ${c.title}", color = if (hidden) Dim else Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            }
            Text((if (builtin) "hazır" else "eklenen") + " · ses ${c.voice} · " + when { hidden -> "KALDIRILDI"; c.locked -> "🔒 kilitli"; c.exclusive -> "💎 özel"; c.premium -> "👑 premium"; else -> "🆓 ücretsiz" } + if (c.fon ?: (c.id in FON_DEFAULT)) " · 🎶 fon" else "", color = Dim, fontSize = 12.sp)
            Row {
                if (!hidden) TextButton(onClick = { load(c) }) { Text("Düzenle") }
                if (hidden) TextButton(onClick = { scope.launch { runCatching { admin.deleteCharacter(c.id) }.onSuccess { msg = "Geri getirildi ✓" }.onFailure { msg = it.message ?: "" }; reload() } }) { Text("Geri getir", color = Gold) }
                else if (builtin && remote.any { it.id == c.id }) TextButton(onClick = { scope.launch { runCatching { admin.deleteCharacter(c.id) }.onSuccess { msg = "Geri getirildi ✓" }; reload() } }) { Text("Varsayılana dön", color = Gold) }
                if (!hidden) TextButton(onClick = {
                    scope.launch {
                        runCatching { if (builtin) admin.hideBuiltin(c.id) else admin.deleteCharacter(c.id) }.onSuccess { msg = "Kaldırıldı ✓" }.onFailure { msg = it.message ?: "" }
                        reload()
                    }
                }) { Text("Sil", color = Red) }
            }
        }
    }
    editId?.let { SoundManager(admin, it) }
}

@Composable
private fun RecordsTab(admin: Admin) {
    val ctx = LocalContext.current
    var keys by remember { mutableStateOf<List<Registry.KeyRow>>(emptyList()) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val issued = remember { admin.issued() }
    val f0 = remember { SimpleDateFormat("d MMM yyyy HH:mm", Locale("tr")) }
    fun reload() = scope.launch { runCatching { admin.keys() }.onSuccess { keys = it }.onFailure { msg = it.message ?: "Hata" } }
    LaunchedEffect(Unit) { reload() }
    if (msg.isNotBlank()) Text(msg, color = Red)
    var uses by remember { mutableStateOf<List<Push.Use>>(emptyList()) }
    LaunchedEffect(Unit) { uses = runCatching { admin.usage() }.getOrDefault(emptyList()) }
    Text("Kullanım durumu (kim, ne zaman kullandı)", color = Gold, fontWeight = FontWeight.Bold)
    if (uses.isEmpty()) Text("Henüz kullanım kaydı yok. Kodlar kullanıldıkça burada görünür.", color = Dim, fontSize = 13.sp)
    uses.take(100).forEach { u ->
        Box2 {
            Text("✅ ${u.label}", color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("Cihaz ${u.device} · ${f0.format(Date(u.time))} · id ${u.id}", color = Dim, fontSize = 12.sp)
        }
    }
    Text("Bu cihazda üretilenler", color = Gold, fontWeight = FontWeight.Bold)
    val f = remember { SimpleDateFormat("d MMM yyyy HH:mm", Locale("tr")) }
    issued.take(60).forEach { i ->
        Box2 {
            Text("${i.kind} · ${i.label}", color = Color.White, fontWeight = FontWeight.SemiBold)
            if (i.code.isNotBlank()) Text("Kod: ${i.code}", color = Gold)
            Text(f.format(Date(i.time)) + " · id ${i.id}", color = Dim, fontSize = 12.sp)
            Row {
                TextButton(onClick = { copy(ctx, if (i.code.isNotBlank()) i.code else i.key) }) { Text("Kopyala") }
                if (i.code.isNotBlank()) TextButton(onClick = { scope.launch { runCatching { admin.disablePromo(i.code) }.onSuccess { msg = "Kod kapatıldı." }.onFailure { msg = it.message ?: "" } } }) { Text("Kodu kapat", color = Red) }
            }
        }
    }
    Text("Kayıt defteri (licenses.json)", color = Gold, fontWeight = FontWeight.Bold)
    keys.reversed().forEach { k ->
        Box2 {
            Text("${k.id} · ${k.plan}" + (if (k.chip.isNotBlank()) " · ${k.chip}" else ""), color = Color.White)
            Text("${k.note} · ${k.created} · ${if (k.status == "active") "etkin" else "iptal"}", color = if (k.status == "active") Color(0xFF6BE38A) else Red, fontSize = 12.sp)
            if (k.device.isNotBlank()) Text("📱 ${k.owner.ifBlank { "Cihaz" }} · ${k.device}", color = Gold, fontSize = 12.sp)
            TextButton(onClick = { scope.launch { runCatching { if (k.status == "active") admin.revoke(k.id) else admin.reactivate(k.id) }; reload() } }) {
                Text(if (k.status == "active") "İptal et" else "Yeniden etkinleştir", color = if (k.status == "active") Red else Gold)
            }
        }
    }
}

@Composable
private fun Dashboard(admin: Admin) {
    var devs by remember { mutableStateOf<List<Admin.Device>?>(null) }
    LaunchedEffect(Unit) { devs = runCatching { admin.devices(admin.usage()) }.getOrNull() }
    val issued = remember { admin.issued() }
    val week = System.currentTimeMillis() - 7 * 86_400_000L
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        StatTile("📱", devs?.size?.toString() ?: "…", "Cihaz", Blue, Modifier.weight(1f))
        StatTile("🟢", devs?.count { it.lastSeen > week }?.toString() ?: "…", "Aktif (7 gün)", Color(0xFF22E36B), Modifier.weight(1f))
        StatTile("👑", devs?.count { it.premium }?.toString() ?: "…", "Premium", RealGold, Modifier.weight(1f))
        StatTile("🔑", issued.size.toString(), "Kod", Gold, Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(icon: String, value: String, label: String, color: Color, modifier: Modifier) {
    Column(modifier.background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(color.copy(alpha = 0.18f), Card)), RoundedCornerShape(16.dp))
        .border(1.dp, color.copy(alpha = 0.7f), RoundedCornerShape(16.dp)).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, fontSize = 16.sp)
        Text(value, color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
        Text(label, color = Dim, fontSize = 10.sp, maxLines = 1)
    }
}

@Composable
private fun DevicesTab(admin: Admin) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var uses by remember { mutableStateOf<List<Push.Use>?>(null) }
    var wallets by remember { mutableStateOf<Map<String, Int>>(emptyMap()) }
    LaunchedEffect(Unit) { runCatching { admin.wallets() }.onSuccess { wallets = it } }
    var tick by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    LaunchedEffect(tick) { uses = runCatching { admin.usage() }.getOrDefault(emptyList()) }
    val f = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    Box2 {
        Text("📱 Cihazlar", color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("EROAİ'yi açan her telefon burada görünür (marka, model, Android, sürüm). Cihaza isim verebilir, yalnızca o cihaza bildirim gönderebilir ve tek dokunuşla lisans etkinleştirebilirsin. Her kod ilk girildiği cihaza otomatik bağlanır; başka telefonda çalışmaz.", color = Dim, fontSize = 13.sp)
        OutlinedButton(onClick = { tick++ }) { Text("Yenile") }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("✓")) Color(0xFF6BE38A) else Red)
    }
    val list = uses?.let { admin.devices(it) }
    when {
        list == null -> Text("Yükleniyor…", color = Dim)
        list.isEmpty() -> Text("Henüz cihaz kaydı yok. Kullanıcılar EROAİ'yi açtıkça (günde bir kez) burada görünür.", color = Dim)
    }
    list?.forEach { d ->
        var open by remember(d.id) { mutableStateOf(false) }
        Box2 {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { open = !open }) {
                Text(if (d.premium) "👑" else "📱", fontSize = 24.sp)
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(d.label.ifBlank { d.name.ifBlank { "${d.brand} ${d.model}".trim().ifBlank { "Bilinmeyen cihaz" } } }, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("${d.brand} ${d.model} · Android ${d.android} · EROAİ ${d.app}".replace("  ", " "), color = Dim, fontSize = 12.sp)
                    Text("Kimlik ${d.id} · son görülme ${f.format(Date(d.lastSeen))}", color = Dim, fontSize = 11.sp)
                }
                Text(if (open) "▲" else "▼", color = Gold)
            }
            if (d.codes.isNotEmpty()) Text("Kodlar: " + d.codes.joinToString(", ") { it.label }, color = RealGold, fontSize = 12.sp)
            Text("💎 Yüklenen: ${wallets[d.id] ?: 0}" + (if (d.elmas >= 0) " · telefondaki bakiye ${d.elmas} · harcanan ${d.spent}" else "") + (if (d.level > 0) " · Seviye ${d.level}" else ""), color = Gold, fontSize = 12.sp)
            if (open) {
                var name by remember(d.id) { mutableStateOf(d.label) }
                Field(name, "Kişinin adı", { name = it.take(40) })
                OutlinedButton(onClick = { admin.setDeviceName(d.id, name); msg = "✓ İsim kaydedildi."; tick++ }) { Text("İsmi kaydet") }
                HorizontalDivider(color = Blue.copy(alpha = 0.3f))
                var title by remember(d.id) { mutableStateOf("") }
                var body by remember(d.id) { mutableStateOf("") }
                Text("Bu cihaza bildirim", color = Gold, fontWeight = FontWeight.SemiBold)
                Field(title, "Başlık", { title = it.take(80) })
                Field(body, "Mesaj", { body = it.take(600) }, lines = 2)
                Button(enabled = title.isNotBlank(), onClick = {
                    scope.launch { runCatching { admin.sendMessage(title, body, "", 0, d.id) }.onSuccess { msg = "✓ Bildirim gönderildi."; title = ""; body = "" }.onFailure { msg = it.message ?: "Hata" } }
                }) { Text("Gönder") }
                HorizontalDivider(color = Blue.copy(alpha = 0.3f))
                Text("💎 Elmas cüzdanı", color = Gold, fontWeight = FontWeight.SemiBold)
                Text("Yüklediğin elmas birkaç dakika içinde bu telefonun cüzdanına geçer ve telefona bildirim gider. Silmek için eksi ile düş.", color = Dim, fontSize = 12.sp)
                var amt by remember(d.id) { mutableStateOf("100") }
                var wBusy by remember(d.id) { mutableStateOf(false) }
                Field(amt, "Elmas miktarı", { amt = it.filter(Char::isDigit).take(6) }, number = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "➕ Elmas yükle", -1 to "➖ Elmas sil").forEach { (sign, label) ->
                        Button(enabled = !wBusy && (amt.toIntOrNull() ?: 0) > 0, colors = ButtonDefaults.buttonColors(containerColor = if (sign > 0) Blue else Red), onClick = {
                            wBusy = true
                            scope.launch {
                                runCatching { admin.addDiamonds(d.id, sign * (amt.toIntOrNull() ?: 0)) }
                                    .onSuccess { now -> msg = "✓ ${d.label.ifBlank { d.id }}: yüklenen toplam $now 💎"; wallets = wallets + (d.id to now) }.onFailure { msg = it.message ?: "Hata" }
                                wBusy = false
                            }
                        }) { Text(label) }
                    }
                }
                HorizontalDivider(color = Blue.copy(alpha = 0.3f))
                Text("Doğrudan lisans etkinleştir", color = RealGold, fontWeight = FontWeight.SemiBold)
                Text("Lisans üretilir, bu cihaza bağlanır ve telefona anında gönderilip kendiliğinden etkinleşir.", color = Dim, fontSize = 12.sp)
                var plan by remember(d.id) { mutableIntStateOf(0) }
                val plans = listOf("haftalik" to "Haftalık", "aylik" to "Aylık", "yillik" to "Yıllık", "sinirsiz" to "Sınırsız")
                Chips(plans.map { it.second }, plan) { plan = it }
                var busy by remember(d.id) { mutableStateOf(false) }
                Button(enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = RealGold, contentColor = Color.Black), onClick = {
                    busy = true
                    scope.launch {
                        runCatching { admin.activateFor(d.id, plans[plan].first, name.ifBlank { d.label }) }
                            .onSuccess { msg = "✓ ${it.label} lisansı ${name.ifBlank { d.id }} cihazına gönderildi."; copy(ctx, it.key) }.onFailure { msg = it.message ?: "Hata" }
                        busy = false
                    }
                }) { Text(if (busy) "Gönderiliyor…" else "👑 ${plans[plan].second} lisansı etkinleştir") }
            }
        }
    }
}

@Composable
private fun SoundsTab(admin: Admin) = SoundManager(admin, null)

/** Karakter seslerini ekle / sil / degistir; giris sesi her karakter icin tek. fixedChip verilirse yalnizca o karakter. */
@Composable
private fun SoundManager(admin: Admin, fixedChip: String?) {
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<Registry.SoundRow>>(emptyList()) }
    var msg by remember { mutableStateOf("") }
    var chip by remember { mutableIntStateOf(0) }
    var kind by remember { mutableIntStateOf(0) } // 0 efekt, 1 giris sesi, 2 fon muzigi, 3 acilis muzigi
    val moods = listOf("Genel", "Gülme", "Ağlama", "Laf sokma", "Kızgın", "Geğirme", "Osurma", "Selam", "Komedi", "Duygusal", "Hüzün", "Sevinç", "Korku", "Heyecan", "Şaşkınlık", "Romantik", "Gerilim", "Alkış", "Geçiş")
    var mood by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var replace by remember { mutableStateOf<Registry.SoundRow?>(null) }
    val chipId = fixedChip ?: Crypto.CHIPS[chip]
    fun reload() = scope.launch { runCatching { admin.sounds() }.onSuccess { list = it }.onFailure { msg = it.message ?: "" } }
    LaunchedEffect(Unit) { reload() }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        val bytes = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        val nameGuess = runCatching { ctx.contentResolver.query(uri, null, null, null, null)?.use { c -> c.moveToFirst(); c.getString(c.getColumnIndexOrThrow(android.provider.OpenableColumns.DISPLAY_NAME)) } }.getOrNull().orEmpty()
        if (bytes == null) { msg = "Dosya okunamadı."; return@rememberLauncherForActivityResult }
        busy = true
        val r = replace
        scope.launch {
            runCatching {
                admin.uploadSound(r?.chip ?: chipId, label.ifBlank { r?.label ?: nameGuess.substringBeforeLast('.') }, bytes, nameGuess.substringAfterLast('.', "mp3"),
                    r?.kind ?: when (kind) { 1 -> "giris"; 2 -> "fon"; 3 -> "acilis"; else -> "efekt" }, r?.id, r?.mood ?: if (mood == 0) "" else moods[mood].lowercase(java.util.Locale("tr")))
            }.onSuccess { msg = if (r != null) "✓ Ses değiştirildi." else "✓ Ses yüklendi; kullanıcılara birkaç dakika içinde iner."; label = ""; replace = null; reload() }
                .onFailure { msg = it.message ?: "Hata" }
            busy = false
        }
    }
    Box2 {
        Text(if (fixedChip == null) "🔊 Karakter sesleri" else "🔊 Bu karakterin sesleri", color = Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("MP3/OGG/WAV (efekt ve giriş en fazla 1,5 MB, fon 10 MB). Efekt: karakter konuşurken duyguya göre çalar. Giriş sesi: karaktere geçilince çalar (her karakterde bir tane; yenisi eskisinin yerine geçer).", color = Dim, fontSize = 13.sp)
        if (fixedChip == null) { Text("Karakter", color = Color.White); Chips(Crypto.CHIP_NAMES, chip) { chip = it } }
        Chips(if (fixedChip == null) listOf("🎵 Efekt", "🚪 Giriş / geçiş sesi", "🎶 Fon müziği", "🎉 Açılış müziği") else listOf("🎵 Efekt", "🚪 Giriş / geçiş sesi", "🎶 Fon müziği"), kind) { kind = it }
        if (kind == 3) Text("Özel gün açılış müziği (kısa tut, 5-15 sn). Yükledikten sonra 🎄 Mod sekmesinde hangi özel günde çalacağını seç.", color = Dim, fontSize = 12.sp)
        if (kind == 2) Text("Fon müziği (en fazla 10 MB): izin verdiğin karakterler konuşmanın altında kısık sesle çalar; DEDE hikâye anlatırken otomatik açar, bitince kapatır; karakter değişince durur. Karakter Karakter sekmesinde \"Fon müziği açabilir\" açık olmalı.", color = Dim, fontSize = 12.sp)
        if (kind != 1) { Text("Duygu / tür (karakter konuşmanın duygusuna göre seçer)", color = Color.White, fontSize = 13.sp); Chips(moods, mood) { mood = it } }
        Field(label, "Sesin adı (örn. Davul, Kitap sayfası)", { label = it.take(40) })
        Button(enabled = !busy, onClick = { replace = null; pick.launch(arrayOf("audio/*")) }) { Text(if (busy) "Yükleniyor…" else "Ses dosyası seç ve yükle") }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("✓")) Color(0xFF6BE38A) else Red)
    }
    val shown = list.filter { fixedChip == null || it.chip == fixedChip }
    if (shown.isEmpty()) Text("Henüz yüklenmiş ses yok.", color = Dim)
    shown.forEach { snd ->
        Box2 {
            Text((when (snd.kind) { "giris" -> "🚪 "; "fon" -> "🎶 "; "acilis" -> "🎉 "; else -> "🔊 " }) + snd.label, color = Color.White, fontWeight = FontWeight.SemiBold)
            Text("${Crypto.CHIP_NAMES.getOrElse(Crypto.CHIPS.indexOf(snd.chip)) { "Tüm karakterler" }} · ${when (snd.kind) { "giris" -> "Giriş sesi"; "fon" -> "Fon müziği"; "acilis" -> "Açılış müziği"; else -> "Efekt" }}${if (snd.mood.isNotBlank()) " · " + snd.mood else ""} · ${snd.size / 1024} KB", color = Dim, fontSize = 12.sp)
            Row {
                TextButton(enabled = !busy, onClick = { replace = snd; pick.launch(arrayOf("audio/*")) }) { Text("Değiştir", color = Gold) }
                TextButton(onClick = { scope.launch { runCatching { admin.deleteSound(snd.id) }.onSuccess { msg = "✓ Silindi."; reload() }.onFailure { msg = it.message ?: "" } } }) { Text("Sil", color = Red) }
            }
        }
    }
}

@Composable
private fun StoreTab(admin: Admin) {
    var loaded by remember { mutableStateOf(false) }
    var wa by remember { mutableStateOf("") }
    var waText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var pinT by remember { mutableStateOf("") }
    var pinB by remember { mutableStateOf("") }
    var base by remember { mutableStateOf(Store.DEFAULT) }
    val plans = remember { mutableStateListOf<Store.Plan>() }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun fill(c: Store.Config) { base = c; wa = c.whatsapp; waText = c.waText; note = c.note; pinT = c.pinTitle; pinB = c.pinBody; plans.clear(); plans.addAll(c.plans); loaded = true }
    LaunchedEffect(Unit) { runCatching { admin.store() }.onSuccess { fill(it) }.onFailure { fill(Store.DEFAULT); msg = "Okunamadı, varsayılanlar gösteriliyor: ${it.message}" } }
    if (!loaded) { Text("Yükleniyor…", color = Dim); return }
    Box2 {
        Text("WhatsApp destek hattı", color = Gold, fontWeight = FontWeight.Bold)
        Text("EROAİ ana ekranında bildirim simgesinin yanında yeşil sohbet düğmesi çıkar; kullanıcılar dokununca bu numaraya WhatsApp'tan yazar. Premium \"Satın al\" talepleri de buraya gelir. Boş bırakırsan düğme gizlenir.", color = Dim, fontSize = 13.sp)
        Field(wa, "Numara (örn. 0532 123 45 67)", { wa = it.take(20) }, number = true)
        if (wa.isNotBlank()) Text("Kaydedilecek: +${Store.cleanNumber(wa)}", color = Dim, fontSize = 12.sp)
        Field(waText, "Hazır mesaj", { waText = it.take(200) })
        if (wa.isNotBlank()) OutlinedButton(onClick = { wa = "" }) { Text("Numarayı sil") }
    }
    Box2 {
        Text("📌 Sabit kampanya mesajı", color = Gold, fontWeight = FontWeight.Bold)
        Text("EROAİ'de Mağaza'nın ve mesaj kutusunun en üstünde sabit durur; altında WhatsApp'tan gönder düğmesi olur. Başlığı boş bırakırsan gizlenir.", color = Dim, fontSize = 13.sp)
        Text("Not: Google Play, puan/yorum karşılığında ödül vermeyi yasaklar; ödülü yorum veya 5 yıldıza bağlama.", color = RealGold, fontSize = 12.sp)
        Field(pinT, "Başlık", { pinT = it.take(60) })
        Field(pinB, "Mesaj", { pinB = it.take(400) }, lines = 3)
    }
    Box2 {
        Text("Premium paketleri", color = Gold, fontWeight = FontWeight.Bold)
        Text("Paket adı, fiyatı ve açıklaması EROAİ'deki \"Premium Satın Al\" sayfasında görünür. Ödeme gelince anahtarı 🔑 Kod sekmesinden üret (Haftalık/Yıllık: seri anahtar; Aylık: tüm karakterler, 1 ay kart).", color = Dim, fontSize = 13.sp)
        plans.forEachIndexed { i, p ->
            Column(Modifier.fillMaxWidth().border(1.dp, Gold.copy(alpha = 0.25f), RoundedCornerShape(12.dp)).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Field(p.name, "Paket adı", { plans[i] = p.copy(name = it.take(40)) })
                Field(p.price, "Fiyat (örn. 250 TL)", { plans[i] = p.copy(price = it.take(20)) })
                Field(p.desc, "Açıklama", { plans[i] = p.copy(desc = it.take(160)) })
                Row {
                    if (i > 0) TextButton(onClick = { plans.removeAt(i); plans.add(i - 1, p) }) { Text("▲ Yukarı") }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { plans.removeAt(i) }) { Text("Sil", color = Red) }
                }
            }
        }
        OutlinedButton(onClick = { plans.add(Store.Plan("p" + System.currentTimeMillis() % 100000, "", "", "")) }) { Text("+ Paket ekle") }
        Field(note, "Sayfa altı notu (isteğe bağlı)", { note = it.take(300) }, lines = 2)
    }
    Button(enabled = !busy, onClick = {
        busy = true; msg = ""
        scope.launch {
            runCatching { admin.saveStore(base.copy(whatsapp = wa, waText = waText, plans = plans.toList(), note = note, pinTitle = pinT, pinBody = pinB)) }
                .onSuccess { msg = "Kaydedildi ✓ Kullanıcılara birkaç dakika içinde gider." }.onFailure { msg = it.message ?: "Hata" }
            busy = false
        }
    }, modifier = Modifier.fillMaxWidth()) { Text(if (busy) "Kaydediliyor…" else "Kaydet ve yayınla") }
    if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("Kaydedildi")) Color(0xFF6BE38A) else Red)
}

@Composable
private fun SettingsTab(admin: Admin) {
    var seed by remember { mutableStateOf("") }
    var token by remember { mutableStateOf("") }
    var repo by remember { mutableStateOf(admin.repo) }
    var msg by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    key(refresh) {
        Box2 {
            Text("Özel imza anahtarı", color = Gold, fontWeight = FontWeight.Bold)
            Text(if (admin.hasKey) "Kayıtlı ✓ (şifreli)" else "Kayıtlı değil", color = if (admin.hasKey) Color(0xFF6BE38A) else Red)
            Text("Bir kerelik: \"Anahtar dosyası seç\"e bas, \"EROAI-gizli-dosyalar.zip\" ya da \"mobil_ozel_anahtar.txt\" dosyasını seç. Elle bir şey yazman gerekmez. Anahtar telefonda şifreli saklanır, sonra girişte yalnızca şifren sorulur. Bu dosyayı kimseyle paylaşma.", color = Dim, fontSize = 13.sp)
            if (admin.hasKey) Text("Tür: ${admin.keyKind}", color = Dim, fontSize = 12.sp)
            val ctx = LocalContext.current
            val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
                uri ?: return@rememberLauncherForActivityResult
                val bytes = runCatching { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
                val hex = bytes?.let { Crypto.parseSeed(it) }
                msg = if (hex == null) "Dosyada geçerli anahtar bulunamadı." else admin.setSeed(hex)
                refresh++
            }
            Button(onClick = { pick.launch(arrayOf("*/*")) }) { Text("Anahtar dosyası seç") }
            Field(seed, "(isteğe bağlı) anahtarı elle yapıştır", { seed = it }, secret = true)
            OutlinedButton(onClick = { msg = admin.setSeed(seed); seed = ""; refresh++ }) { Text("Doğrula ve kaydet") }
        }
        Box2 {
            Text("GitHub bağlantısı (bir kez)", color = Gold, fontWeight = FontWeight.Bold)
            Text(if (admin.hasToken) "Bağlı ✓" else "Bağlı değil", color = if (admin.hasToken) Color(0xFF6BE38A) else Red)
            Text("Lisans anahtarı üretmek için gerekmez. Promosyon kodu ve bildirim göndermek için gerekir.\n1) \"GitHub'a bağlan\"a bas, GitHub açılır (izinler hazır seçili).\n2) En alttaki yeşil \"Generate token\"a bas.\n3) Çıkan ghp_… metnini kopyala, buraya yapıştır, Kaydet'e bas.", color = Dim, fontSize = 13.sp)
            val ctx = LocalContext.current
            Button(onClick = {
                runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://github.com/settings/tokens/new?scopes=public_repo&description=ERHAN%20AI%20Yonetici"))) }
            }) { Text("GitHub'a bağlan") }
            Field(token, "Jetonu yapıştır (ghp_…)", { token = it }, secret = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = token.isNotBlank(), onClick = { scope.launch { msg = admin.setToken(token); token = ""; refresh++ } }) { Text("Kaydet") }
                OutlinedButton(onClick = { scope.launch { msg = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { admin.gh.check() } }.getOrElse { it.message ?: "Hata" } } }) { Text("Test et") }
            }
            Field(repo, "Lisans deposu", { repo = it })
            TextButton(onClick = { admin.repo = repo; msg = "Depo kaydedildi." }) { Text("Depoyu kaydet") }
        }
    }
    if (msg.isNotBlank()) Text(msg, color = Color.White)
}


@Composable
private fun SeasonTab(admin: Admin) {
    val scope = rememberCoroutineScope()
    var cfg by remember { mutableStateOf<Store.Config?>(null) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var mode by remember { mutableIntStateOf(0) }
    var hats by remember { mutableStateOf(true) }
    var text by remember { mutableStateOf("") }
    val palette = listOf("#FFFFFF" to "Beyaz", "#FFD54F" to "Altın", "#FF5252" to "Kırmızı", "#69F0AE" to "Yeşil", "#40C4FF" to "Mavi", "#E040FB" to "Mor", "#FFAB40" to "Turuncu", "#FF80AB" to "Pembe")
    var color by remember { mutableIntStateOf(0) }
    var size by remember { mutableFloatStateOf(15f) }
    LaunchedEffect(Unit) {
        runCatching { admin.store() }.onSuccess { c -> cfg = c; mode = Store.SEASONS.indexOfFirst { it.first == c.season }.coerceAtLeast(0); hats = c.hats; text = c.seasonText
            color = palette.indexOfFirst { it.first.equals(c.seasonColor, true) }.coerceAtLeast(0); size = c.seasonSize.toFloat() }
            .onFailure { msg = it.message ?: "Hata" }
    }
    Box2 {
        Text("🎄 Mevsim ve özel gün modu", color = Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("EROAİ'de ana sayfa ve tüm ekranlarda efekt gösterir; karakter adları da moda göre süslenir: yılbaşında kar, yılbaşı ışıkları ve karakterlerde Noel Baba şapkası; kışta kar; ilkbaharda çiçek yaprakları; yazda güneş; sonbaharda yapraklar; bayramda hilal ve yıldızlar. \"Kapalı\" seçersen hepsi kaldırılır. Kullanıcılara birkaç dakika içinde gider.", color = Dim, fontSize = 13.sp)
        Chips(Store.SEASONS.map { it.second }, mode) { mode = it }
        val m = Store.SEASONS[mode].first
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🎅 Karakterlerde Noel Baba şapkası", color = Color.White)
                Text("Sen kapatana kadar kalır (mod Kapalı değilse).", color = Dim, fontSize = 12.sp)
            }
            Switch(hats, { hats = it })
        }
        Field(text, "Kutlama yazısı (boş = yok), örn. Mutlu yıllar! / Bayramınız kutlu olsun", { text = it.take(80) })
        Text("Yazı rengi", color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            palette.forEachIndexed { i, p -> Box(Modifier.size(30.dp).background(Color(android.graphics.Color.parseColor(p.first)), RoundedCornerShape(15.dp))
                .border(if (i == color) 3.dp else 1.dp, if (i == color) Gold else Color(0x55FFFFFF), RoundedCornerShape(15.dp)).clickable { color = i }) }
        }
        Text("Yazı büyüklüğü: ${size.toInt()}", color = Color.White)
        Slider(size, { size = it }, valueRange = 10f..28f, steps = 17)
        if (text.isNotBlank()) Text(text, color = Color(android.graphics.Color.parseColor(palette[color].first)), fontSize = size.toInt().sp, fontWeight = FontWeight.Black,
            modifier = Modifier.background(Color(0xCC0B1220), RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 4.dp))
        Button(enabled = !busy && cfg != null, onClick = {
            busy = true; msg = ""
            scope.launch {
                runCatching { admin.saveStore(admin.store().copy(season = m, hats = hats, seasonText = text, seasonColor = palette[color].first, seasonSize = size.toInt())) }
                    .onSuccess { msg = "✓ Kaydedildi; kullanıcılara birkaç dakika içinde gider." }.onFailure { msg = "Hata: " + (it.message ?: "") }
                busy = false
            }
        }) { Text(if (busy) "Kaydediliyor…" else "Kaydet") }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("✓")) Color(0xFF6BE38A) else Red)
    }
    OpeningBox(admin)
}


/** Ozel gun acilis muzigi: hangi gunde, hangi muzik (yerlesik ya da yuklenen) uygulama acilirken calsin. */
@Composable
private fun OpeningBox(admin: Admin) {
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(true) }
    val items = remember { mutableStateListOf<Store.Occasion>() }
    var uploads by remember { mutableStateOf(listOf<Pair<String, String>>()) }
    var loaded by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        runCatching { admin.opening() }.onSuccess { on = it.on; items.clear(); items.addAll(it.items); loaded = true }.onFailure { msg = it.message ?: "Hata" }
        runCatching { admin.sounds() }.onSuccess { l -> uploads = l.filter { it.kind == "acilis" }.map { it.id to ("Yüklenen: " + it.label) } }
    }
    Box2 {
        Text("🎉 Özel gün açılış müziği", color = Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text("Tarih yok: hangisini AKTİF yaparsan EROAİ açılırken o çalar (birden fazla aktifse listede üstteki). Kendi müziğini Sesler sekmesinden \"🎉 Açılış müziği\" olarak yükleyip burada seçebilirsin.", color = Dim, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) { Text("Açılış müzikleri açık", color = Color.White, modifier = Modifier.weight(1f)); Switch(on, { on = it }) }
        val choices = Store.BUILTIN_MUSIC + uploads
        items.forEachIndexed { i, it ->
            Column(Modifier.fillMaxWidth().padding(vertical = 5.dp).background(Color(0x22008CFF), RoundedCornerShape(14.dp)).padding(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Field(it.name, "Özel gün adı", { v -> items[i] = items[i].copy(name = v.take(60)) }) }
                    Switch(it.on, { v -> items[i] = items[i].copy(on = v) })
                }
                Text(if (it.on) "● AKTİF — açılışta çalar" else "○ Kapalı", color = if (it.on) Color(0xFF6BE38A) else Dim, fontSize = 12.sp)
                Chips(choices.map { c -> c.second }, choices.indexOfFirst { c -> c.first == it.music }) { k -> items[i] = items[i].copy(music = choices[k].first) }
                TextButton(onClick = { items.removeAt(i) }) { Text("Sil", color = Red) }
            }
        }
        Row {
            TextButton(onClick = { items.add(Store.Occasion("o" + System.currentTimeMillis() % 100000, "Yeni özel gün", "", "", "builtin:bayram", false)) }) { Text("+ Özel gün ekle", color = Gold) }
            TextButton(onClick = { items.clear(); items.addAll(Store.OCCASIONS) }) { Text("Varsayılanlara dön", color = Dim) }
        }
        Button(enabled = loaded && !busy, onClick = {
            busy = true; msg = ""
            scope.launch {
                runCatching { admin.saveOpening(Store.Opening(on, items.toList())) }
                    .onSuccess { msg = "✓ Kaydedildi; kullanıcılara birkaç dakika içinde gider." }.onFailure { msg = "Hata: " + (it.message ?: "") }
                busy = false
            }
        }) { Text(if (busy) "Kaydediliyor…" else "Kaydet") }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("✓")) Color(0xFF6BE38A) else Red)
    }
}
