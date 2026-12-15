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

private val Gold = Color(0xFFF5B942)
private val Red = Color(0xFFFF3B30)
private val Card = Color(0xFF151012)
private val Dim = Color(0xFFA89FA3)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Gizli anahtarlar ekranda: ekran goruntusu/son uygulamalar onizlemesi engellenir
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        val admin = Admin(this)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Gold, secondary = Red, background = Color.Black, surface = Card)) {
                Surface(Modifier.fillMaxSize(), color = Color.Black) {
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
    Column(Modifier.fillMaxWidth().background(Card, RoundedCornerShape(16.dp)).border(1.dp, Gold.copy(alpha = 0.4f), RoundedCornerShape(16.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(options: List<String>, sel: Int, on: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { i, o ->
            Text(o, color = if (i == sel) Color.Black else Color.White, fontSize = 13.sp,
                modifier = Modifier.background(if (i == sel) Gold else Color(0xFF241A1C), RoundedCornerShape(12.dp)).clickable { on(i) }.padding(horizontal = 10.dp, vertical = 7.dp))
        }
    }
}

private fun copy(ctx: Context, t: String) = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("ERHAN AI", t))
private fun share(ctx: Context, t: String) = ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, t), "Paylaş"))

@Composable
private fun Lock(admin: Admin, onOk: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val first = !admin.hasPin
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(28.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("ERHAN AI", color = Red, fontSize = 34.sp, fontWeight = FontWeight.Black)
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
private fun Home(admin: Admin) {
    var tab by remember { mutableIntStateOf(if (admin.hasKey && admin.hasToken) 0 else 3) }
    val tabs = listOf("🔑 Kod Üret", "🔔 Bildirim", "📋 Kayıtlar", "⚙ Ayarlar")
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ERHAN AI", color = Red, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text("  Yönetici", color = Gold, fontSize = 18.sp)
        }
        TabRow(tab, containerColor = Color.Black, contentColor = Gold) {
            tabs.forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t, fontSize = 12.sp, maxLines = 1) }) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab != 3 && (!admin.hasKey || !admin.hasToken)) Text("Önce ⚙ Ayarlar sekmesinden imza anahtarını ve GitHub jetonunu gir.", color = Red)
            when (tab) {
                0 -> CodeTab(admin)
                1 -> MessageTab(admin)
                2 -> RecordsTab(admin)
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
            modifier = Modifier.background(if (all) Gold else Color(0xFF241A1C), RoundedCornerShape(12.dp)).clickable { onAll() }.padding(horizontal = 10.dp, vertical = 7.dp))
        Crypto.CHIPS.drop(1).forEachIndexed { i, id ->
            val on = !all && id in selected
            Text((if (on) "✓ " else "") + Crypto.CHIP_NAMES[i + 1], color = if (on) Color.Black else Color.White, fontSize = 13.sp,
                modifier = Modifier.background(if (on) Gold else Color(0xFF241A1C), RoundedCornerShape(12.dp)).clickable { onToggle(id) }.padding(horizontal = 10.dp, vertical = 7.dp))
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
        CharacterPicker(all, sel.toSet(), onAll = { all = true; sel.clear() }) { id -> all = false; if (id in sel) sel.remove(id) else sel.add(id); if (sel.isEmpty()) all = true }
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
                    val r = when (kind) {
                        0 -> admin.createPromo(code, admin.createMulti(unit, n, chips, "promo $code", 0), expires, note)
                        1 -> admin.createMulti(unit, n, chips, note, 365)
                        else -> admin.createSerial(Crypto.PLANS.keys.toList()[plan], note, 365)
                    }
                    if (device.isNotBlank()) {
                        val shown = if (r.code.isNotBlank()) r.code else r.key
                        admin.sendMessage("Sana özel ERHAN AI kodu 🎁", "${r.label}\nKodun: $shown\nMenü > Promosyon Kodu bölümüne yapıştır.", "", 24 * 30, device)
                    }
                    r
                }.onSuccess { made = it; if (kind == 0) code = Crypto.randomCode() }.onFailure { msg = it.message ?: it.javaClass.simpleName }
                busy = false
            }
        }) { Text(if (busy) "Oluşturuluyor ve GitHub'a gönderiliyor…" else "Üret ve GitHub'a gönder") }
        if (msg.isNotBlank()) Text("Hata: $msg", color = Red)
    }
    Result(made)
}

@Composable
private fun Result(i: Admin.Issued?) {
    val ctx = LocalContext.current
    i ?: return
    Box2 {
        Text("Oluşturuldu ve GitHub'a gönderildi ✓", color = Color(0xFF6BE38A), fontWeight = FontWeight.Bold)
        Text(i.label, color = Gold)
        if (i.code.isNotBlank()) Text("Promosyon kodu: ${i.code}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(i.key, color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        val text = if (i.code.isNotBlank()) i.code else i.key
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { copy(ctx, text) }) { Text("Kopyala") }
            OutlinedButton(onClick = { share(ctx, (if (i.code.isNotBlank()) "ERHAN AI promosyon kodun: ${i.code}\nUygulamada Menü > Promosyon Kodu bölümüne yaz." else "ERHAN AI anahtarın:\n${i.key}\nUygulamada Menü > Promosyon Kodu bölümüne yapıştır.")) }) { Text("Paylaş") }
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
    var hours by remember { mutableStateOf("72") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var list by remember { mutableStateOf<List<Registry.MsgRow>>(emptyList()) }
    val scope = rememberCoroutineScope()
    fun reload() = scope.launch { runCatching { admin.messages() }.onSuccess { list = it } }
    LaunchedEffect(Unit) { reload() }
    Box2 {
        Text("Bildirim gönder", color = Gold, fontWeight = FontWeight.Bold)
        Text("Uygulaması açık olanlara ~1 dk, kapalı olanlara ~15 dk içinde bildirim olarak düşer; konuşma açıksa asistan sesle okur.", color = Dim, fontSize = 13.sp)
        Text("Kime?", color = Color.White)
        Chips(listOf("Herkese", "Bireysel", "Karakter kullananlara"), target) { target = it }
        if (target == 1) {
            Field(to, "Cihaz kimliği (birden fazlaysa virgülle)", { to = it.uppercase().take(400) })
            Text("Kullanıcı kimliğini uygulamada Menü > Promosyon Kodu ekranında görür (ör. ERH-AB12CD).", color = Dim, fontSize = 12.sp)
        }
        if (target == 2) Chips(Crypto.CHIP_NAMES.drop(1), chip - 1) { chip = it + 1 }
        Field(title, "Başlık", { title = it.take(80) })
        Field(body, "Mesaj", { body = it.take(1000) }, lines = 3)
        Field(hours, "Kaç saat geçerli (0 = süresiz)", { hours = it.filter { c -> c.isDigit() }.take(5) }, number = true)
        Button(enabled = !busy && title.isNotBlank() && (target != 1 || to.isNotBlank()), onClick = {
            busy = true; msg = ""
            scope.launch {
                runCatching { admin.sendMessage(title, body, if (target == 2) Crypto.CHIPS[chip] else "", hours.toIntOrNull() ?: 0, if (target == 1) to else "") }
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

@Composable
private fun RecordsTab(admin: Admin) {
    val ctx = LocalContext.current
    var keys by remember { mutableStateOf<List<Registry.KeyRow>>(emptyList()) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val issued = remember { admin.issued() }
    fun reload() = scope.launch { runCatching { admin.keys() }.onSuccess { keys = it }.onFailure { msg = it.message ?: "Hata" } }
    LaunchedEffect(Unit) { reload() }
    if (msg.isNotBlank()) Text(msg, color = Red)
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
            TextButton(onClick = { scope.launch { runCatching { if (k.status == "active") admin.revoke(k.id) else admin.reactivate(k.id) }; reload() } }) {
                Text(if (k.status == "active") "İptal et" else "Yeniden etkinleştir", color = if (k.status == "active") Red else Gold)
            }
        }
    }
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
            Text("Sana verilen \"ERHAN_yonetici_anahtari.txt\" dosyasını seç (ya da masaüstü sari_yonetici gizli anahtarını). ERHAN AI'nin tanıdığı anahtarla eşleşmezse kabul edilmez. Bu dosyayı kimseyle paylaşma.", color = Dim, fontSize = 13.sp)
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
            Field(seed, "veya anahtarı yapıştır (64 hex)", { seed = it }, secret = true)
            OutlinedButton(onClick = { msg = admin.setSeed(seed); seed = ""; refresh++ }) { Text("Doğrula ve kaydet") }
        }
        Box2 {
            Text("GitHub bağlantısı", color = Gold, fontWeight = FontWeight.Bold)
            Text(if (admin.hasToken) "Jeton kayıtlı ✓" else "Jeton yok", color = if (admin.hasToken) Color(0xFF6BE38A) else Red)
            Text("GitHub > Settings > Developer settings > Fine-grained token: yalnızca lisans deposu, Contents: Read and write.", color = Dim, fontSize = 13.sp)
            Field(repo, "Lisans deposu (kullanıcı/depo)", { repo = it })
            Field(token, "GitHub jetonu", { token = it }, secret = true)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { admin.repo = repo; if (token.isNotBlank()) admin.setToken(token); token = ""; refresh++; msg = "Kaydedildi." }) { Text("Kaydet") }
                OutlinedButton(onClick = { scope.launch { msg = runCatching { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { admin.gh.check() } }.getOrElse { it.message ?: "Hata" } } }) { Text("Bağlantıyı test et") }
            }
        }
    }
    if (msg.isNotBlank()) Text(msg, color = Color.White)
}
