package com.erhanyaman.sari.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.data.Personal
import com.erhanyaman.sari.data.Personal.Kind
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Form alanlarini cizer; degerler [values] haritasinda tutulur. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonalFields(fields: List<Personal.Field>, values: MutableMap<String, String>, accent: Color = Gold) {
    fields.forEach { f ->
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            when (f.kind) {
                Kind.CONSENT -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(values[f.key] == "evet", { values[f.key] = if (it) "evet" else "" },
                        colors = CheckboxDefaults.colors(checkedColor = accent, uncheckedColor = TextDim))
                    Text(f.label, color = Color(0xFFEDE9E1), fontSize = 15.sp)
                }
                Kind.CHOICE -> {
                    Text(f.label + if (f.required) " *" else "", color = Color(0xFFEDE9E1), fontSize = 16.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        f.options.forEach { o ->
                            val sel = values[f.key] == o
                            Box(Modifier.background(if (sel) accent.copy(alpha = 0.25f) else Color(0xFF15110E), RoundedCornerShape(14.dp))
                                .border(1.dp, if (sel) accent else Color(0xFF3A2F25), RoundedCornerShape(14.dp))
                                .clickable { values[f.key] = if (sel) "" else o }.padding(horizontal = 14.dp, vertical = 9.dp)) {
                                Text(o, color = if (sel) Color.White else Color(0xFFCFC6CB), fontSize = 14.sp)
                            }
                        }
                    }
                }
                else -> OutlinedTextField(
                    value = values[f.key] ?: "",
                    onValueChange = { v -> values[f.key] = if (f.kind == Kind.NUMBER) v.filter { it.isDigit() || it == ',' || it == '.' }.take(6) else v.take(600) },
                    label = { Text(f.label + if (f.required) " *" else "") },
                    placeholder = if (f.hint.isNotBlank()) ({ Text(f.hint, color = TextDim) }) else null,
                    singleLine = f.kind != Kind.MULTILINE,
                    minLines = if (f.kind == Kind.MULTILINE) 2 else 1,
                    keyboardOptions = KeyboardOptions(keyboardType = if (f.kind == Kind.NUMBER) KeyboardType.Decimal else KeyboardType.Text),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, unfocusedBorderColor = Color(0xFF3A2F25),
                        focusedLabelColor = accent, unfocusedLabelColor = TextDim, focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = accent),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Ilk acilis sihirbazi: ad, hitap, yas, boy, tercihler, hakkinda. */
@Composable
fun OnboardingScreen(vm: MainViewModel, onDone: () -> Unit) {
    val app = vm.app
    val values = remember { mutableStateMapOf<String, String>().apply { putAll(Personal.profile(app)) } }
    var step by remember { mutableStateOf(0) }
    var err by remember { mutableStateOf("") }
    val pages = listOf(
        Personal.PROFILE_FIELDS.filter { it.key in setOf("name", "gender", "hitap", "hitapCustom") },
        Personal.PROFILE_FIELDS.filter { it.key == "age" || it.key == "height" },
        Personal.PROFILE_FIELDS.filter { it.key == "likes" || it.key == "about" },
    )
    val allChips by app.chips.chips.collectAsState()
    val erhan = allChips.firstOrNull { it.id == "erhan" } ?: allChips.first()
    // Son adimda tum calisma izinleri istenir (mikrofon, bildirim, rehber, arama)
    val perms = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()) { onDone() }
    val permList = buildList {
        add(android.Manifest.permission.RECORD_AUDIO); add(android.Manifest.permission.READ_CONTACTS); add(android.Manifest.permission.CALL_PHONE)
        add(android.Manifest.permission.READ_CALL_LOG); add(android.Manifest.permission.READ_PHONE_STATE); add(android.Manifest.permission.ANSWER_PHONE_CALLS)
        if (android.os.Build.VERSION.SDK_INT >= 33) add(android.Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()
    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Portrait(erhan, Modifier.size(150.dp).border(2.dp, Color(erhan.color), CircleShape))
            Logo(34.sp)
            Text(when (step) { 0 -> "Hoş geldin! Seni tanıyalım."; 1 -> "Biraz daha…"; else -> "Son adım" }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Bilgilerin yalnızca bu cihazda şifreli saklanır. İstediğin zaman Ayarlar > Profilim'den değiştirip silebilirsin.", color = TextDim, fontSize = 14.sp, textAlign = TextAlign.Center)
            Text("Adım ${step + 1} / ${pages.size}", color = Gold, fontSize = 13.sp)
            if (step == pages.lastIndex) Text("\"Başla\"ya basınca ERHAN AI'nin arka planda çalışabilmesi için gereken izinler istenecek; ardından erişilebilirlik ve pil ayarları ekranı açılır.", color = TextDim, fontSize = 13.sp, textAlign = TextAlign.Center)
            Panel { PersonalFields(pages[step], values) }
            if (err.isNotBlank()) Text(err, color = Color(0xFFFF6B6B))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    if (step > 0) step-- else { app.settings.onboardingDone = true; onDone() }
                }) { Text(if (step > 0) "Geri" else "Şimdilik geç", color = TextDim) }
                Button(onClick = {
                    val miss = Personal.missingRequired(pages[step], values)
                    if (miss != null) { err = "\"${miss.label}\" alanını doldur."; return@Button }
                    err = ""
                    if (step < pages.lastIndex) step++ else {
                        Personal.saveProfile(app, values.toMap())
                        app.settings.onboardingDone = true
                        perms.launch(permList)
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = RealGold, contentColor = Color.Black)) {
                    Text(if (step < pages.lastIndex) "İleri" else "Başla")
                }
            }
        }
    }
}

/** Ayarlar > Profilim ve Hitap. */
@Composable
fun ProfilePage(vm: MainViewModel) {
    val app = vm.app
    val values = remember { mutableStateMapOf<String, String>().apply { putAll(Personal.profile(app)) } }
    var msg by remember { mutableStateOf("") }
    var ask by remember { mutableStateOf(false) }
    Hint("Karakterler sana bu bilgilerle hitap eder ve cevaplarını buna göre ayarlar. Bilgiler cihazında şifreli saklanır.")
    Panel { PersonalFields(Personal.PROFILE_FIELDS, values) }
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlineButton("Kaydet") {
            val miss = Personal.missingRequired(Personal.PROFILE_FIELDS, values)
            if (miss != null) msg = "\"${miss.label}\" alanını doldur." else { Personal.saveProfile(app, values.toMap()); msg = "Kaydedildi. Sana artık \"${Personal.address(app)}\" diye hitap edilecek." }
        }
        OutlineButton("Sil") { ask = true }
    }
    if (msg.isNotBlank()) Hint(msg)
    SectionLabel("Karakter Bilgilerim")
    Hint("Karakterlere verdiğin kişisel bilgiler. Dokunarak düzenle.")
    Personal.FORMS.values.forEach { f ->
        val chip = app.chips.byId(f.chipId) ?: return@forEach
        val filled = Personal.form(app, f.chipId).isNotEmpty()
        NeonRow({ Portrait(chip, Modifier.size(40.dp)) }, "${chip.name} · ${f.title}", if (filled) "Kayıtlı" else "Boş") { vm.pendingForm = f.chipId }
    }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = CardFill,
        title = { Text("Profil silinsin mi?", color = Color.White) },
        text = { Text("Ad, hitap ve hakkındaki bilgiler silinir. Karakter bilgilerin ayrı silinir.", color = TextDim) },
        confirmButton = { TextButton(onClick = { app.secure.delete(Personal.PROFILE_KEY); values.clear(); ask = false; msg = "Profil silindi." }) { Text("Sil", color = Color(0xFFFF6B6B)) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Vazgeç", color = Gold) } })
}

/** Karakter ilk secildiginde (veya profilden) acilan kisisellestirme formu. */
@Composable
fun CharacterFormDialog(vm: MainViewModel) {
    val app = vm.app
    val id = vm.pendingForm ?: return
    val form = Personal.FORMS[id] ?: run { vm.pendingForm = null; return }
    val chip = app.chips.byId(id) ?: run { vm.pendingForm = null; return }
    val accent = Color(chip.color)
    val values = remember(id) { mutableStateMapOf<String, String>().apply { putAll(Personal.form(app, id)) } }
    var err by remember(id) { mutableStateOf("") }
    val close = { Personal.markFormAsked(app, id); vm.pendingForm = null }
    AlertDialog(
        onDismissRequest = close,
        containerColor = CardFill,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Portrait(chip, Modifier.size(46.dp).border(1.5.dp, accent, CircleShape))
                Spacer(Modifier.size(10.dp))
                Column { Text(chip.name, color = accent, fontWeight = FontWeight.Bold); Text(form.title, color = Color.White, fontSize = 16.sp) }
            }
        },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(form.intro, color = TextDim, fontSize = 14.sp)
                PersonalFields(form.fields, values, accent)
                if (form.sensitive) Text("🔒 Bu bilgiler cihazında şifreli tutulur; Ayarlar > Profilim'den silebilirsin.", color = TextDim, fontSize = 12.sp)
                if (err.isNotBlank()) Text(err, color = Color(0xFFFF6B6B))
            }
        },
        confirmButton = {
            Button(onClick = {
                val miss = Personal.missingRequired(form.fields, values)
                if (miss != null) { err = if (miss.kind == Kind.CONSENT) "Kaydetmek için onay kutusunu işaretle." else "\"${miss.label}\" alanını doldur."; return@Button }
                Personal.saveForm(app, id, values.toMap())
                close()
                if (app.voice.active && app.chips.active.value.id == id) app.voice.restartForChip()
            }, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.Black)) { Text("Kaydet") }
        },
        dismissButton = {
            Row {
                if (Personal.form(app, id).isNotEmpty()) TextButton(onClick = { Personal.deleteForm(app, id); Personal.markFormAsked(app, id); vm.pendingForm = null }) { Text("Sil", color = Color(0xFFFF6B6B)) }
                TextButton(onClick = close) { Text("Sonra", color = TextDim) }
            }
        },
    )
}

/** Karakter bazli sohbet gecmisi. */
@Composable
fun CharacterHistoryPage(vm: MainViewModel) {
    val app = vm.app
    val dao = app.db.dao()
    val chips by app.chips.chips.collectAsState()
    val active by app.chips.active.collectAsState()
    var sel by remember { mutableStateOf(active.id) }
    var ask by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val msgs by remember(sel) { dao.messagesFlow(sel) }.collectAsState(initial = emptyList())
    val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    val chip = chips.firstOrNull { it.id == sel } ?: active
    Hint("Her karakterin kendi sohbet geçmişi ve hafızası vardır; karakter kaldığı yerden devam eder.")
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips.size) { i ->
            val c = chips[i]
            Column(Modifier.clickable { sel = c.id }, horizontalAlignment = Alignment.CenterHorizontally) {
                Portrait(c, Modifier.size(54.dp).border(if (c.id == sel) 2.dp else 0.5.dp, if (c.id == sel) Color(c.color) else Color(0xFF3A2F25), CircleShape))
                Text(c.name, color = if (c.id == sel) Color(c.color) else TextDim, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
    OutlineButton("${chip.name} geçmişini temizle") { ask = true }
    if (msgs.isEmpty()) Hint("${chip.name} ile henüz konuşma yok.")
    msgs.takeLast(300).reversed().forEach { m ->
        Column(Modifier.fillMaxWidth().background(if (m.role == "user") Color(0xFF14120F) else CardFill, RoundedCornerShape(18.dp)).padding(14.dp)) {
            Text((if (m.role == "user") "Sen" else chip.name) + " · " + fmt.format(Date(m.time)), color = if (m.role == "user") Gold else Color(chip.color), fontSize = 12.sp)
            Text(m.text, color = Color(0xFFEDE9E1), fontSize = 16.sp)
        }
    }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, containerColor = CardFill,
        title = { Text("${chip.name} geçmişi silinsin mi?", color = Color.White) },
        text = { Text("Bu karakterle olan konuşmalar ve ona özel hafıza notları silinir. Diğer karakterler etkilenmez.", color = TextDim) },
        confirmButton = { TextButton(onClick = { val id = sel; scope.launch { dao.clearMessages(id); dao.clearNotes(id) }; ask = false }) { Text("Sil", color = Color(0xFFFF6B6B)) } },
        dismissButton = { TextButton(onClick = { ask = false }) { Text("Vazgeç", color = Gold) } })
    Spacer(Modifier.height(10.dp))
}

/** Karakter bazli ilerleme takibi: tarihli olcumler ve notlar, aylik karsilastirma. */
@Composable
fun ProgressPage(vm: MainViewModel) {
    val app = vm.app
    val chips by app.chips.chips.collectAsState()
    val active by app.chips.active.collectAsState()
    var sel by remember { mutableStateOf(active.id) }
    var tick by remember { mutableStateOf(0) }
    val chip = chips.firstOrNull { it.id == sel } ?: active
    val accent = Color(chip.color)
    val entries = remember(sel, tick) { com.erhanyaman.sari.data.Progress.list(app, sel).sortedByDescending { it.time } }
    val summary = remember(sel, tick) { com.erhanyaman.sari.data.Progress.summary(entries) }
    val metrics = com.erhanyaman.sari.data.Progress.METRICS[sel].orEmpty()
    val vals = remember(sel) { mutableStateMapOf<String, String>() }
    var note by remember(sel) { mutableStateOf("") }
    val fmt = remember { SimpleDateFormat("d MMM yyyy HH:mm", Locale("tr")) }
    Hint("Her karakter kendi alanındaki gelişimini takip eder. Konuşurken \"bu ay 82 kilo oldum\" demen de yeterli; karakter kendisi kaydeder.")
    androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(chips.size) { i ->
            val c = chips[i]
            Column(Modifier.clickable { sel = c.id }, horizontalAlignment = Alignment.CenterHorizontally) {
                Portrait(c, Modifier.size(54.dp).border(if (c.id == sel) 2.dp else 0.5.dp, if (c.id == sel) Color(c.color) else Color(0xFF3A2F25), CircleShape))
                Text(c.name, color = if (c.id == sel) Color(c.color) else TextDim, fontSize = 10.sp, maxLines = 1)
            }
        }
    }
    Panel {
        Text("${chip.name} · yeni kayıt", color = accent, fontWeight = FontWeight.Bold)
        metrics.forEach { m ->
            OutlinedTextField(vals[m] ?: "", { v -> vals[m] = v.filter { it.isDigit() || it == ',' || it == '.' }.take(7) }, label = { Text(m.replaceFirstChar { it.titlecase(Locale("tr")) }) },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = accent, unfocusedLabelColor = TextDim))
        }
        OutlinedTextField(note, { note = it.take(400) }, label = { Text("Not (bitirdiğin konu, gelişme…)") }, modifier = Modifier.fillMaxWidth(), minLines = 2,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = accent, focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = accent, unfocusedLabelColor = TextDim))
        OutlineButton("Kaydet") {
            val v = vals.mapNotNull { (k, s) -> s.replace(',', '.').toDoubleOrNull()?.let { k to it } }.toMap()
            if (v.isNotEmpty() || note.isNotBlank()) {
                com.erhanyaman.sari.data.Progress.add(app, sel, note, v); vals.clear(); note = ""; tick++
            }
        }
    }
    if (summary.isNotBlank()) Panel { Text("Özet", color = accent, fontWeight = FontWeight.Bold); Text(summary, color = Color(0xFFEDE9E1), fontSize = 15.sp) }
    if (entries.isEmpty()) Hint("${chip.name} için henüz kayıt yok.")
    entries.take(100).forEach { e ->
        Row(Modifier.fillMaxWidth().background(CardFill, RoundedCornerShape(16.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(fmt.format(Date(e.time)), color = accent, fontSize = 12.sp)
                if (e.values.isNotEmpty()) Text(e.values.entries.joinToString(" · ") { "${it.key} ${it.value}" }, color = Color.White, fontSize = 15.sp)
                if (e.note.isNotBlank()) Text(e.note, color = Color(0xFFCFC6CB), fontSize = 14.sp)
            }
            TextButton(onClick = { com.erhanyaman.sari.data.Progress.remove(app, sel, e.time); tick++ }) { Text("Sil", color = Color(0xFFFF6B6B)) }
        }
    }
}

/** Promosyon kodu girisi. */
@Composable
fun PromoPage(vm: MainViewModel) {
    val app = vm.app
    var code by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val st by app.license.status.collectAsState()
    Hint("Sana verilen promosyon kodunu, seri anahtarı (SARI-…) veya karakter kartını (ERHN-…) buraya yaz. Geçerliyse hemen açılır.")
    Panel {
        OutlinedTextField(code, { code = it.take(200) }, label = { Text("Promosyon kodu") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Gold, focusedTextColor = Color.White, unfocusedTextColor = Color.White, focusedLabelColor = Gold, unfocusedLabelColor = TextDim))
        OutlineButton(if (busy) "Kontrol ediliyor…" else "Kodu kullan") {
            if (busy) return@OutlineButton
            busy = true
            scope.launch { msg = app.license.redeemPromo(code); if (app.license.isValid) code = ""; busy = false }
        }
        if (msg.isNotBlank()) Text(msg, color = if (st.valid) Color(0xFF6BE38A) else Color(0xFFFF8A80))
    }
    Panel { Text("Lisans durumu", color = Gold, fontWeight = FontWeight.Bold); Text(st.text, color = Color(0xFFEDE9E1)) }
    Panel {
        Text("Cihaz kimliğin", color = Gold, fontWeight = FontWeight.Bold)
        val clip = androidx.compose.ui.platform.LocalClipboardManager.current
        Text(app.settings.installId, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { clip.setText(androidx.compose.ui.text.AnnotatedString(app.settings.installId)) })
        Hint("Sana özel kod veya mesaj gönderilmesi için bu kimliği yöneticiye ilet (dokununca kopyalanır).")
    }
    val passes by app.passes.list.collectAsState()
    if (passes.isNotEmpty()) Panel {
        Text("Karakter kartların", color = Gold, fontWeight = FontWeight.Bold)
        val f = remember { SimpleDateFormat("d MMM yyyy HH:mm", Locale("tr")) }
        passes.forEach { p ->
            val now = System.currentTimeMillis()
            Text(p.pass.label() + " · " + when { p.pass.unlimited -> "süresiz"; p.valid(now) -> "bitiş " + f.format(Date(p.expiresAt)); else -> "süresi doldu" },
                color = if (p.valid(now)) Color(0xFF6BE38A) else TextDim, fontSize = 14.sp)
        }
    }
}

/** Telefona gelen mesajlar ve arama kaydi: ERHAN AI icinde rahatca okunur. */
@Composable
fun PhoneLogPage(vm: MainViewModel) {
    val app = vm.app
    val ctx = androidx.compose.ui.platform.LocalContext.current
    var tab by remember { mutableStateOf(0) }
    var tick by remember { mutableStateOf(0) }
    val msgs = remember(tick) { com.erhanyaman.sari.phone.Incoming.load(app).reversed() }
    val calls = remember(tick) { com.erhanyaman.sari.phone.Incoming.calls(app, 150) }
    val f = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { kotlinx.coroutines.delay(5000); tick++ } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("💬 Mesajlar (${msgs.size})", "📞 Aramalar").forEachIndexed { i, t ->
            Text(t, color = if (tab == i) Color.Black else Color.White, fontWeight = FontWeight.Bold,
                modifier = Modifier.background(if (tab == i) Gold else Color(0xFF241A1C), RoundedCornerShape(14.dp)).clickable { tab = i }.padding(horizontal = 14.dp, vertical = 9.dp))
        }
    }
    if (tab == 0) {
        if (!com.erhanyaman.sari.phone.Incoming.hasListenerAccess(app)) {
            Hint("Mesajların buraya gelmesi için Bildirim erişimi gerekli.")
            OutlineButton("Bildirim erişimini aç") { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
        if (msgs.isEmpty()) Hint("Henüz mesaj yok. Yeni gelen WhatsApp, SMS, Telegram mesajları burada görünür.")
        else OutlineButton("Hepsini okundu say") { com.erhanyaman.sari.phone.Incoming.markSaid(app) { true }; tick++ }
        msgs.take(150).forEach { m ->
            Column(Modifier.fillMaxWidth().background(if (m.said) CardFill else Color(0xFF2A1A10), RoundedCornerShape(16.dp)).padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(m.sender, color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${m.app} · ${f.format(Date(m.time))}", color = Gold, fontSize = 11.sp)
                }
                Text(m.text, color = Color(0xFFEDE9E1), fontSize = 15.sp)
                if (!m.said) Text("yeni", color = Color(0xFFFF8A3D), fontSize = 11.sp)
            }
        }
    } else {
        if (!com.erhanyaman.sari.phone.Incoming.hasCallLog(app)) Hint("Arama kaydı için Ayarlar > İzinler > Arama kaydı iznini ver.")
        calls.forEach { c ->
            Row(Modifier.fillMaxWidth().background(CardFill, RoundedCornerShape(16.dp)).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(when (c.type) { android.provider.CallLog.Calls.MISSED_TYPE -> "↙️"; android.provider.CallLog.Calls.OUTGOING_TYPE -> "↗️"; android.provider.CallLog.Calls.INCOMING_TYPE -> "↘️"; else -> "⛔" }, fontSize = 20.sp)
                Spacer(Modifier.size(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(c.label, color = if (c.type == android.provider.CallLog.Calls.MISSED_TYPE) Color(0xFFFF6B6B) else Color.White, fontWeight = FontWeight.Bold)
                    Text((if (c.name.isNotBlank() && c.number.isNotBlank()) c.number + " · " else "") + c.typeText + " · " + f.format(Date(c.time)) + (if (c.duration > 0) " · ${c.duration / 60} dk ${c.duration % 60} sn" else ""),
                        color = TextDim, fontSize = 12.sp)
                }
                if (c.number.isNotBlank()) Text("Ara", color = Gold, modifier = Modifier.clickable {
                    runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_DIAL, android.net.Uri.parse("tel:" + c.number)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }.padding(8.dp))
            }
        }
    }
}
