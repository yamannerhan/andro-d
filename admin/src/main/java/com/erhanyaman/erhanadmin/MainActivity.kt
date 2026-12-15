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
    var tab by remember { mutableIntStateOf(if (admin.hasKey && admin.hasToken) 0 else 5) }
    val tabs = listOf("Kart", "Seri", "Promosyon", "Duyuru", "Kayıtlar", "Ayarlar")
    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("ERHAN AI", color = Red, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Text("  Yönetici", color = Gold, fontSize = 18.sp)
        }
        ScrollableTabRow(tab, edgePadding = 8.dp, containerColor = Color.Black, contentColor = Gold) {
            tabs.forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (tab != 5 && (!admin.hasKey || !admin.hasToken)) Text("Önce Ayarlar sekmesinden özel anahtarı ve GitHub jetonunu gir.", color = Red)
            when (tab) {
                0 -> PassTab(admin)
                1 -> SerialTab(admin)
                2 -> PromoTab(admin)
                3 -> MessageTab(admin)
                4 -> RecordsTab(admin)
                else -> SettingsTab(admin)
            }
        }
    }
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
private fun PassTab(admin: Admin) {
    var chip by remember { mutableIntStateOf(0) }
    var unit by remember { mutableIntStateOf(2) }
    var amount by remember { mutableStateOf("1") }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var made by remember { mutableStateOf<Admin.Issued?>(null) }
    val scope = rememberCoroutineScope()
    Box2 {
        Text("Karakter kartı (ERHN-)", color = Gold, fontWeight = FontWeight.Bold)
        Text("Seçtiğin karakteri (veya tüm premium karakterleri) belirlediğin süre boyunca açar. Süre, kullanıcı kartı girdiği anda başlar.", color = Dim, fontSize = 13.sp)
        Text("Karakter", color = Color.White); Chips(Crypto.CHIP_NAMES, chip) { chip = it }
        Text("Süre", color = Color.White); Chips(Crypto.UNITS.values.toList(), unit - 1) { unit = it + 1 }
        if (unit != 6) Field(amount, "Kaç ${listOf("", "saat", "gün", "hafta", "ay", "yıl")[unit]}?", { amount = it.filter { c -> c.isDigit() }.take(4) }, number = true)
        Field(note, "Not (kime verildi)", { note = it })
        Button(enabled = !busy, onClick = {
            busy = true; msg = ""; made = null
            scope.launch {
                runCatching { admin.createPass(unit, amount.toIntOrNull() ?: 1, chip, note, 365) }.onSuccess { made = it }.onFailure { msg = it.message ?: "Hata" }
                busy = false
            }
        }) { Text(if (busy) "Oluşturuluyor…" else "Kart üret ve push et") }
        if (msg.isNotBlank()) Text(msg, color = Red)
    }
    Result(made)
}

@Composable
private fun SerialTab(admin: Admin) {
    var plan by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var made by remember { mutableStateOf<Admin.Issued?>(null) }
    val scope = rememberCoroutineScope()
    val plans = Crypto.PLANS.keys.toList()
    Box2 {
        Text("Seri anahtar (SARI-)", color = Gold, fontWeight = FontWeight.Bold)
        Text("Masaüstü SARI ile birebir uyumlu lisans. Haftalık, yıllık ve sınırsız tüm premium karakterleri açar.", color = Dim, fontSize = 13.sp)
        Chips(listOf("Günlük", "Haftalık", "Yıllık", "Sınırsız"), plan) { plan = it }
        Field(note, "Not (kime verildi)", { note = it })
        Button(enabled = !busy, onClick = {
            busy = true; msg = ""; made = null
            scope.launch { runCatching { admin.createSerial(plans[plan], note, 365) }.onSuccess { made = it }.onFailure { msg = it.message ?: "Hata" }; busy = false }
        }) { Text(if (busy) "Oluşturuluyor…" else "Seri üret ve push et") }
        if (msg.isNotBlank()) Text(msg, color = Red)
    }
    Result(made)
}

@Composable
private fun PromoTab(admin: Admin) {
    var code by remember { mutableStateOf(Crypto.randomCode()) }
    var kind by remember { mutableIntStateOf(0) }
    var chip by remember { mutableIntStateOf(0) }
    var unit by remember { mutableIntStateOf(2) }
    var amount by remember { mutableStateOf("1") }
    var plan by remember { mutableIntStateOf(1) }
    var expires by remember { mutableStateOf(SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() + 30L * 86_400_000L))) }
    var note by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var made by remember { mutableStateOf<Admin.Issued?>(null) }
    val scope = rememberCoroutineScope()
    Box2 {
        Text("Promosyon kodu", color = Gold, fontWeight = FontWeight.Bold)
        Text("Kısa bir kod üretir. Kod depoda açık yazılmaz (yalnız özeti ve şifreli anahtar). Kullanıcı kodu girince arkadaki kart/seri etkinleşir.", color = Dim, fontSize = 13.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { Field(code, "Kod", { code = it.uppercase().filter { c -> c.isLetterOrDigit() || c == '-' }.take(32) }) }
            TextButton(onClick = { code = Crypto.randomCode() }) { Text("Rastgele") }
        }
        Text("Ne açsın?", color = Color.White); Chips(listOf("Karakter kartı", "Seri lisans"), kind) { kind = it }
        if (kind == 0) {
            Chips(Crypto.CHIP_NAMES, chip) { chip = it }
            Chips(Crypto.UNITS.values.toList(), unit - 1) { unit = it + 1 }
            if (unit != 6) Field(amount, "Kaç ${listOf("", "saat", "gün", "hafta", "ay", "yıl")[unit]}?", { amount = it.filter { c -> c.isDigit() }.take(4) }, number = true)
        } else Chips(listOf("Günlük", "Haftalık", "Yıllık", "Sınırsız"), plan) { plan = it }
        Field(expires, "Kodun son kullanım tarihi (YYYY-AA-GG, boş = süresiz)", { expires = it.take(10) })
        Field(note, "Kullanıcıya gösterilecek not", { note = it })
        Button(enabled = !busy, onClick = {
            busy = true; msg = ""; made = null
            scope.launch {
                runCatching {
                    val base = if (kind == 0) admin.createPass(unit, amount.toIntOrNull() ?: 1, chip, "promo $code", 0)
                    else admin.createSerial(Crypto.PLANS.keys.toList()[plan], "promo $code", 0)
                    admin.createPromo(code, base, expires, note)
                }.onSuccess { made = it; code = Crypto.randomCode() }.onFailure { msg = it.message ?: "Hata" }
                busy = false
            }
        }) { Text(if (busy) "Oluşturuluyor…" else "Promosyon üret ve push et") }
        if (msg.isNotBlank()) Text(msg, color = Red)
        Text("Not: Bir promosyon kodu birden fazla kişi tarafından kullanılabilir; tek kişilik vermek için Kart veya Seri sekmesini kullan.", color = Dim, fontSize = 12.sp)
    }
    Result(made)
}

@Composable
private fun MessageTab(admin: Admin) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var chip by remember { mutableIntStateOf(0) }
    var hours by remember { mutableStateOf("72") }
    var busy by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var list by remember { mutableStateOf<List<Registry.MsgRow>>(emptyList()) }
    val scope = rememberCoroutineScope()
    fun reload() = scope.launch { runCatching { admin.messages() }.onSuccess { list = it } }
    LaunchedEffect(Unit) { reload() }
    Box2 {
        Text("Duyuru / bildirim gönder", color = Gold, fontWeight = FontWeight.Bold)
        Text("Uygulama açık olan kullanıcılara yaklaşık 1 dakika içinde, kapalı olanlara 15 dakika içinde bildirim olarak ulaşır. Konuşma açıksa asistan sesle okur.", color = Dim, fontSize = 13.sp)
        Field(title, "Başlık", { title = it.take(80) })
        Field(body, "Mesaj", { body = it.take(1000) }, lines = 3)
        Text("Hedef", color = Color.White); Chips(listOf("Herkes") + Crypto.CHIP_NAMES.drop(1), chip) { chip = it }
        Field(hours, "Kaç saat geçerli (0 = süresiz)", { hours = it.filter { c -> c.isDigit() }.take(5) }, number = true)
        Button(enabled = !busy && title.isNotBlank(), onClick = {
            busy = true; msg = ""
            scope.launch {
                runCatching { admin.sendMessage(title, body, if (chip == 0) "" else Crypto.CHIPS[chip], hours.toIntOrNull() ?: 0) }
                    .onSuccess { msg = "Gönderildi ✓"; title = ""; body = ""; reload() }.onFailure { msg = it.message ?: "Hata" }
                busy = false
            }
        }) { Text(if (busy) "Gönderiliyor…" else "Gönder") }
        if (msg.isNotBlank()) Text(msg, color = if (msg.startsWith("Gönderildi")) Color(0xFF6BE38A) else Red)
    }
    val f = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    list.forEach { m ->
        Box2 {
            Text(m.title, color = Color.White, fontWeight = FontWeight.Bold)
            if (m.body.isNotBlank()) Text(m.body, color = Dim)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(f.format(Date(m.time)) + if (m.chip.isNotBlank()) " · ${m.chip}" else "", color = Gold, fontSize = 12.sp, modifier = Modifier.weight(1f))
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
            Text("Masaüstündeki sari_yonetici aracının kullandığı gizli anahtar dosyasının içeriğini (64 hex) yapıştır. Uygulamadaki açık anahtarla eşleşmezse kabul edilmez. Bu anahtarı kimseyle paylaşma.", color = Dim, fontSize = 13.sp)
            Field(seed, "Özel anahtar (hex)", { seed = it }, secret = true)
            Button(onClick = { msg = admin.setSeed(seed); seed = ""; refresh++ }) { Text("Doğrula ve kaydet") }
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
