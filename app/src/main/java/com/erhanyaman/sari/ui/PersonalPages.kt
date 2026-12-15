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
        Personal.PROFILE_FIELDS.filter { it.key == "name" || it.key == "hitap" },
        Personal.PROFILE_FIELDS.filter { it.key == "age" || it.key == "height" },
        Personal.PROFILE_FIELDS.filter { it.key == "likes" || it.key == "about" },
    )
    val allChips by app.chips.chips.collectAsState()
    val erhan = allChips.firstOrNull { it.id == "erhan" } ?: allChips.first()
    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding().verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Portrait(erhan, Modifier.size(150.dp).border(2.dp, Color(erhan.color), CircleShape))
            Logo(34.sp)
            Text(when (step) { 0 -> "Hoş geldin! Seni tanıyalım."; 1 -> "Biraz daha…"; else -> "Son adım" }, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Bilgilerin yalnızca bu cihazda şifreli saklanır. İstediğin zaman Ayarlar > Profilim'den değiştirip silebilirsin.", color = TextDim, fontSize = 14.sp, textAlign = TextAlign.Center)
            Text("Adım ${step + 1} / ${pages.size}", color = Gold, fontSize = 13.sp)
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
                        onDone()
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
