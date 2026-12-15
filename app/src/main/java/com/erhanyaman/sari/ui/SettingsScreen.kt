package com.erhanyaman.sari.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ListAlt
import androidx.compose.material.icons.filled.AutoMode
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.erhanyaman.sari.BuildConfig
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.automation.Automations
import com.erhanyaman.sari.command.Level
import com.erhanyaman.sari.memory.Automation
import com.erhanyaman.sari.memory.ContactAlias
import com.erhanyaman.sari.memory.GroupAlias
import com.erhanyaman.sari.memory.MemoryNote
import com.erhanyaman.sari.update.Updater
import com.erhanyaman.sari.vision.SariAccessibilityService
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class Section(val id: String, val title: String, val sub: String, val icon: ImageVector, val needsLicense: Boolean)

private val sections = listOf(
    Section("license", "Lisans", "Seri anahtar, plan ve süre", Icons.Filled.Key, false),
    Section("gemini", "Gemini API", "API anahtarı, bağlantı testi, model", Icons.Filled.SmartToy, false),
    Section("voice", "Ses", "Konuşma, sesli yanıt, konuşma modu", Icons.Filled.RecordVoiceOver, true),
    Section("groups", "WhatsApp Grupları ve Kişiler", "Grup ve kişi eşleştirmeleri", Icons.Filled.Groups, true),
    Section("memory", "Hafıza", "Kaydedilen bilgiler ve gizlilik", Icons.Filled.Psychology, true),
    Section("auto", "Otomasyonlar", "Zamanlı görevler ve uyarılar", Icons.Filled.AutoMode, true),
    Section("perms", "İzinler ve Güvenlik", "Android izinleri, erişilebilirlik, yetki seviyeleri", Icons.Filled.Security, false),
    Section("device", "Cihaz Bilgisi", "Phone Core: donanım ve sistem", Icons.Filled.PhoneAndroid, false),
    Section("update", "Güncelleme", "GitHub'dan yeni sürüm", Icons.Filled.SystemUpdate, false),
    Section("logs", "Kayıtlar", "API kullanımı ve hata kayıtları", Icons.AutoMirrored.Filled.ListAlt, false),
    Section("theme", "Tema", "Koyu / açık / sistem", Icons.Filled.Palette, false),
    Section("about", "Hakkında", "Sürüm, tasarımcı, gizlilik", Icons.Filled.Info, false),
)

@Composable
fun SettingsScreen(vm: MainViewModel, activity: MainActivity) {
    var page by remember { mutableStateOf<String?>(settingsPageRequest.value) }
    LaunchedEffect(settingsPageRequest.value) { settingsPageRequest.value?.let { page = it; settingsPageRequest.value = null } }
    val lic by vm.app.license.status.collectAsState()
    BackHandler(enabled = page != null) { page = null }
    val p = page
    if (p == null) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Text("Ayarlar", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(8.dp)) }
            if (!lic.valid) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)) {
                    Text("Lisans etkin değil: ${lic.text}\nKilitli bölümler lisans girilince açılır.", Modifier.padding(14.dp))
                }
            }
            items(sections) { s ->
                val locked = s.needsLicense && !lic.valid
                Card(Modifier.fillMaxWidth().clickable(enabled = !locked) { page = s.id }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(s.icon, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.title, fontWeight = FontWeight.SemiBold)
                            Text(s.sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Icon(if (locked) Icons.Filled.Lock else Icons.Filled.ChevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { page = null }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Geri") }
                Text(sections.firstOrNull { it.id == p }?.title ?: "", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (p) {
                    "license" -> LicensePage(vm)
                    "gemini" -> GeminiPage(vm)
                    "voice" -> VoicePage(vm)
                    "groups" -> GroupsPage(vm)
                    "memory" -> MemoryPage(vm)
                    "auto" -> AutomationPage(vm)
                    "perms" -> PermissionsPage(vm, activity)
                    "device" -> DevicePage(vm)
                    "update" -> UpdatePage(vm)
                    "logs" -> LogsPage(vm)
                    "theme" -> ThemePage(vm)
                    else -> AboutPage()
                }
            }
        }
    }
}

@Composable
private fun Panel(content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { content() }
    }
}

@Composable
private fun Note(t: String) = Text(t, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

// ---------------------------------------------------------------- Lisans
@Composable
private fun LicensePage(vm: MainViewModel) {
    val app = vm.app
    val st by app.license.status.collectAsState()
    var key by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Panel {
        Text(if (st.valid) "Lisans etkin" else "Lisans etkin değil", fontWeight = FontWeight.Bold, color = if (st.valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        Text(st.text)
        if (st.plan.isNotBlank()) InfoLine("Tür", "${st.tier} (${st.plan})")
        if (st.id.isNotBlank()) InfoLine("Anahtar kimliği", st.id)
        if (st.expires > 0) InfoLine("Bitiş", SimpleDateFormat("d MMMM yyyy HH:mm", Locale("tr")).format(Date(st.expires * 1000)))
        Note("Kayıt defteri: github.com/${app.license.repo}/blob/main/licenses.json")
    }
    Panel {
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), label = { Text("Seri anahtar (SARI-XXXXX-…)") }, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy && key.isNotBlank(), onClick = {
                busy = true
                scope.launch { msg = app.license.activate(key).text; if (app.license.isValid) key = ""; busy = false }
            }) { Text("Etkinleştir") }
            OutlinedButton(enabled = !busy, onClick = { busy = true; scope.launch { msg = app.license.refresh(online = true).text; busy = false } }) { Text("Çevrimiçi doğrula") }
        }
        if (st.plan.isNotBlank()) OutlinedButton(onClick = { scope.launch { msg = app.license.remove() } }) { Text("Lisansı bu telefondan kaldır") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (msg.isNotBlank()) Text(msg)
    }
    Panel {
        Text("GitHub erişim jetonu (isteğe bağlı)", fontWeight = FontWeight.SemiBold)
        Note("Lisans deposu özel (private) ise okuma yetkili bir jeton girin. Jeton şifreli saklanır.")
        var tok by remember { mutableStateOf("") }
        OutlinedTextField(tok, { tok = it }, Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation(), label = { Text("ghp_… / github_pat_…") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = tok.isNotBlank(), onClick = { app.secure.put("github_token", tok.trim()); tok = ""; msg = "Jeton kaydedildi." }) { Text("Kaydet") }
            OutlinedButton(onClick = { app.secure.delete("github_token"); msg = "Jeton silindi." }) { Text("Sil") }
        }
    }
}

// ---------------------------------------------------------------- Gemini
@Composable
private fun GeminiPage(vm: MainViewModel) {
    val app = vm.app
    val scope = rememberCoroutineScope()
    val tick by app.settings.changes.collectAsState()
    var key by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var menu by remember { mutableStateOf(false) }
    val configured = remember(tick, msg) { app.gemini.isConfigured }
    val model = remember(tick) { app.settings.model }
    Panel {
        Text(if (configured) "Durum: Anahtar kayıtlı" else "Durum: Bağlı değil", fontWeight = FontWeight.Bold,
            color = if (configured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
        OutlinedTextField(key, { key = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text(if (configured) "Yeni API anahtarı (değiştirmek için)" else "Gemini API anahtarı") },
            visualTransformation = PasswordVisualTransformation())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy && key.isNotBlank(), onClick = {
                busy = true
                scope.launch {
                    msg = try {
                        val r = app.gemini.test(key.trim())
                        app.gemini.apiKey = key.trim(); key = ""
                        app.settings.model = ""
                        "$r Anahtar şifreli olarak kaydedildi."
                    } catch (e: Exception) { "Bağlantı başarısız: ${e.message}" }
                    busy = false
                }
            }) { Text("Test et ve kaydet") }
            if (configured) OutlinedButton(onClick = { app.gemini.apiKey = null; app.settings.model = ""; msg = "Bağlantı kesildi, anahtar silindi." }) { Text("Bağlantıyı kes") }
        }
        if (configured) OutlinedButton(enabled = !busy, onClick = {
            busy = true
            scope.launch { msg = try { app.gemini.test(app.gemini.apiKey!!) } catch (e: Exception) { "Bağlantı başarısız: ${e.message}" }; busy = false }
        }) { Text("Mevcut bağlantıyı test et") }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (msg.isNotBlank()) Text(msg)
        Note("Anahtarı aistudio.google.com/apikey adresinden alabilirsiniz. Anahtar kaynak koda yazılmaz; Android Keystore ile şifrelenmiş olarak yalnızca bu telefonda saklanır. Uyarı: Kişisel APK'da anahtar cihazda durduğundan, root yetkisi olan biri cihazdan çıkarabilir. Anahtarınızı başkasıyla paylaşmayın; Google AI Studio'da kullanım sınırı koyabilirsiniz.")
    }
    if (configured) Panel {
        Text("Model", fontWeight = FontWeight.SemiBold)
        Text(model.ifBlank { "Otomatik (ilk istekte API'den seçilir)" })
        OutlinedButton(onClick = {
            scope.launch {
                models = try { app.gemini.listModels() } catch (e: Exception) { msg = "Model listesi alınamadı: ${e.message}"; emptyList() }
                menu = models.isNotEmpty()
            }
        }) { Text("Modelleri API'den getir ve seç") }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Otomatik seçim") }, onClick = { app.settings.model = ""; menu = false })
            models.forEach { m -> DropdownMenuItem(text = { Text(m) }, onClick = { app.settings.model = m; menu = false }) }
        }
        Note("Model adları koda sabit yazılmadı; liste Google'ın güncel model API'sinden gelir.")
    }
}

// ---------------------------------------------------------------- Ses
@Composable
private fun VoicePage(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    val info by vm.app.voice.ttsInfo.collectAsState()
    val ctx = LocalContext.current
    Panel {
        ToggleRow("Yanıtları sesli oku", remember(tick) { s.speakReplies }) { s.speakReplies = it }
        ToggleRow("Konuşma modu (yanıttan sonra tekrar dinle)", remember(tick) { s.conversationMode }) { s.conversationMode = it }
        Note("Konuşma modu yalnızca SARI ekrandayken çalışır. Arka planda gizli dinleme yapılmaz; mikrofon durdur düğmesiyle her an kapatılır.")
    }
    Panel {
        Text("Konuşma hızı: ${"%.1f".format(s.speechRate)}")
        Slider(remember(tick) { s.speechRate }, { s.speechRate = it }, valueRange = 0.6f..1.6f)
        Text("Ses tonu: ${"%.1f".format(s.speechPitch)}")
        Slider(remember(tick) { s.speechPitch }, { s.speechPitch = it }, valueRange = 0.6f..1.6f)
        Text(info)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.app.voice.speak("Merhaba, ben SARI. Size nasıl yardımcı olabilirim?") }) { Text("Sesi dene") }
            OutlinedButton(onClick = { runCatching { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text("Metin okuma ayarları") }
        }
        Note("Konuşma tanıma: ${if (vm.app.voice.recognitionAvailable) "cihazda mevcut (tr-TR)" else "bulunamadı – Google uygulamasını güncelleyin"}")
    }
}

@Composable
private fun ToggleRow(title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

// ---------------------------------------------------------------- Gruplar ve kisiler
@Composable
private fun GroupsPage(vm: MainViewModel) {
    val dao = vm.app.db.dao()
    val groups by dao.groupsFlow().collectAsState(initial = emptyList())
    val contacts by dao.contactsFlow().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    var gName by remember { mutableStateOf("") }
    var gReal by remember { mutableStateOf("") }
    var gAlias by remember { mutableStateOf("") }
    var editingGroup by remember { mutableStateOf<GroupAlias?>(null) }
    Panel {
        Text("WhatsApp grubu tanıt", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(gReal, { gReal = it }, Modifier.fillMaxWidth(), label = { Text("Gerçek grup adı (WhatsApp'taki gibi)") }, singleLine = true)
        OutlinedTextField(gName, { gName = it }, Modifier.fillMaxWidth(), label = { Text("SARI adı (örn. Grup 1)") }, singleLine = true)
        OutlinedTextField(gAlias, { gAlias = it }, Modifier.fillMaxWidth(), label = { Text("Diğer adlar (virgülle)") })
        Button(enabled = gName.isNotBlank() && gReal.isNotBlank(), onClick = {
            scope.launch {
                dao.upsertGroup((editingGroup ?: GroupAlias(sariName = "", realName = "")).copy(sariName = gName.trim(), realName = gReal.trim(), aliases = gAlias.trim()))
                gName = ""; gReal = ""; gAlias = ""; editingGroup = null
            }
        }) { Text(if (editingGroup != null) "Güncelle" else "Kaydet") }
        Note("Grup adı WhatsApp'taki adla birebir aynı olmalı. SARI aramada birebir eşleşmeyi doğrular; aynı adda birden fazla sohbet varsa otomatik seçim yapmaz.")
    }
    groups.forEach { g ->
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(g.sariName, fontWeight = FontWeight.Bold)
                    Text(g.realName)
                    if (g.aliases.isNotBlank()) Note("Diğer adlar: ${g.aliases}")
                }
                IconButton(onClick = { editingGroup = g; gName = g.sariName; gReal = g.realName; gAlias = g.aliases }) { Icon(Icons.Filled.Edit, "Düzenle") }
                IconButton(onClick = { scope.launch { dao.deleteGroup(g) } }) { Icon(Icons.Filled.Delete, "Sil") }
            }
        }
    }
    HorizontalDivider()
    var cName by remember { mutableStateOf("") }
    var cDisplay by remember { mutableStateOf("") }
    var cPhone by remember { mutableStateOf("") }
    Panel {
        Text("Kişi takma adı", fontWeight = FontWeight.SemiBold)
        OutlinedTextField(cName, { cName = it }, Modifier.fillMaxWidth(), label = { Text("SARI adı (örn. Patron)") }, singleLine = true)
        OutlinedTextField(cDisplay, { cDisplay = it }, Modifier.fillMaxWidth(), label = { Text("Kişinin adı") }, singleLine = true)
        OutlinedTextField(cPhone, { cPhone = it }, Modifier.fillMaxWidth(), label = { Text("Telefon (05xx…)") }, singleLine = true)
        Button(enabled = cName.isNotBlank() && cPhone.isNotBlank(), onClick = {
            scope.launch { dao.upsertContact(ContactAlias(sariName = cName.trim(), displayName = cDisplay.trim().ifBlank { cName.trim() }, phone = cPhone.trim())); cName = ""; cDisplay = ""; cPhone = "" }
        }) { Text("Kaydet") }
        Note("Rehber izni verirseniz rehberdeki kişiler de doğrudan adlarıyla bulunur.")
    }
    contacts.forEach { c ->
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text(c.sariName, fontWeight = FontWeight.Bold); Text("${c.displayName} · ${c.phone}") }
                IconButton(onClick = { scope.launch { dao.deleteContact(c) } }) { Icon(Icons.Filled.Delete, "Sil") }
            }
        }
    }
}

// ---------------------------------------------------------------- Hafiza
@Composable
private fun MemoryPage(vm: MainViewModel) {
    val dao = vm.app.db.dao()
    val notes by dao.notesFlow().collectAsState(initial = emptyList())
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    val scope = rememberCoroutineScope()
    var newNote by remember { mutableStateOf("") }
    Panel {
        ToggleRow("Hassas bilgileri kaydetme (şifre, kart, kimlik…)", remember(tick) { s.blockSensitiveMemory }) { s.blockSensitiveMemory = it }
        OutlinedTextField(newNote, { newNote = it }, Modifier.fillMaxWidth(), label = { Text("Yeni bilgi") })
        Button(enabled = newNote.isNotBlank(), onClick = { scope.launch { dao.insertNote(MemoryNote(kind = "bilgi", text = newNote.trim())); newNote = "" } }) { Text("Ekle") }
        Note("Uygulama ve grup eşleştirmeleri kendi bölümlerinde tutulur. Notlar Gemini sohbetinde bağlam olarak kullanılır.")
    }
    notes.forEach { n ->
        var edit by remember(n.id) { mutableStateOf(false) }
        var txt by remember(n.id) { mutableStateOf(n.text) }
        Panel {
            if (edit) {
                OutlinedTextField(txt, { txt = it }, Modifier.fillMaxWidth())
                Button(onClick = { scope.launch { dao.updateNote(n.copy(text = txt)); edit = false } }) { Text("Kaydet") }
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                Text(n.text, Modifier.weight(1f).clickable { edit = true })
                IconButton(onClick = { scope.launch { dao.deleteNote(n) } }) { Icon(Icons.Filled.Delete, "Sil") }
            }
        }
    }
    OutlinedButton(onClick = {
        vm.app.scope.launch {
            vm.app.assistant.request(Level.HIGH, "Tüm hafızayı sil", listOf("Silinecek" to "${notes.size} not + sohbet geçmişi", "Geri alma" to "Mümkün değil"),
                "Tüm hafıza notları ve sohbet geçmişi kalıcı olarak silinecek.") {
                notes.forEach { dao.deleteNote(it) }; dao.clearMessages(); "Hafıza ve sohbet geçmişi silindi."
            }
        }
    }) { Text("Tüm hafızayı sil (yüksek güvenlik)") }
}

// ---------------------------------------------------------------- Otomasyon
@Composable
private fun AutomationPage(vm: MainViewModel) {
    val app = vm.app
    val dao = app.db.dao()
    val list by dao.automationsFlow().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val types = listOf("daily_reminder" to "Günlük hatırlatma", "daily_weather" to "Sabah hava durumu", "battery" to "Pil düşük uyarısı", "open_app_daily" to "Belirli saatte uygulama aç (bildirimle)")
    var type by remember { mutableIntStateOf(0) }
    var label by remember { mutableStateOf("") }
    var param by remember { mutableStateOf("") }
    var hour by remember { mutableStateOf("8") }
    var minute by remember { mutableStateOf("0") }
    Panel {
        Text("Yeni otomasyon", fontWeight = FontWeight.SemiBold)
        types.forEachIndexed { i, (_, t) ->
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { type = i }) { RadioButton(type == i, { type = i }); Text(t) }
        }
        val t = types[type].first
        OutlinedTextField(label, { label = it }, Modifier.fillMaxWidth(), label = { Text("Başlık / hatırlatma metni") }, singleLine = true)
        when (t) {
            "daily_weather" -> OutlinedTextField(param, { param = it }, Modifier.fillMaxWidth(), label = { Text("Şehir") }, singleLine = true)
            "battery" -> OutlinedTextField(param, { param = it.filter(Char::isDigit) }, Modifier.fillMaxWidth(), label = { Text("Eşik (%)") }, singleLine = true)
            "open_app_daily" -> OutlinedTextField(param, { param = it }, Modifier.fillMaxWidth(), label = { Text("Paket adı (Uygulamalar sekmesinde görünür)") }, singleLine = true)
        }
        if (t != "battery") Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(hour, { hour = it.filter(Char::isDigit).take(2) }, Modifier.width(90.dp), label = { Text("Saat") }, singleLine = true)
            OutlinedTextField(minute, { minute = it.filter(Char::isDigit).take(2) }, Modifier.width(90.dp), label = { Text("Dakika") }, singleLine = true)
        }
        Button(onClick = {
            scope.launch {
                val a = Automation(type = t, label = label.ifBlank { types[type].second }, param = param.trim(),
                    hour = hour.toIntOrNull()?.coerceIn(0, 23) ?: 8, minute = minute.toIntOrNull()?.coerceIn(0, 59) ?: 0)
                val id = dao.insertAutomation(a)
                Automations.schedule(app, a.copy(id = id))
                label = ""; param = ""
            }
        }) { Text("Ekle") }
        Note("Otomasyonlar Android WorkManager ile çalışır; Android pil optimizasyonu nedeniyle birkaç dakika gecikebilir. Android 10+ arka plandan uygulama açmaya izin vermez, bu yüzden 'uygulama aç' otomasyonu dokununca açan bir bildirim gösterir. Xiaomi'de SARI için Pil tasarrufu > Kısıtlama yok ve Otomatik başlatma'yı açın.")
    }
    list.forEach { a ->
        Panel {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.label, fontWeight = FontWeight.Bold)
                    Note(when (a.type) {
                        "reminder" -> "Tek seferlik: " + SimpleDateFormat("d MMM HH:mm", Locale("tr")).format(Date(a.at))
                        "battery" -> "Pil %${a.param.ifBlank { "20" }} altına inince"
                        else -> "Her gün %02d:%02d".format(a.hour, a.minute) + if (a.param.isNotBlank()) " · ${a.param}" else ""
                    })
                }
                Switch(a.enabled, { on -> scope.launch { val u = a.copy(enabled = on); dao.updateAutomation(u); Automations.schedule(app, u) } })
                IconButton(onClick = { scope.launch { Automations.cancel(app, a.id); dao.deleteAutomation(a) } }) { Icon(Icons.Filled.Delete, "Sil") }
            }
        }
    }
}

// ---------------------------------------------------------------- Izinler
@Composable
private fun PermissionsPage(vm: MainViewModel, activity: MainActivity) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    fun granted(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    LaunchedEffect(Unit) { refresh++ }
    key(refresh) {
        Panel {
            PermRow("Mikrofon", "Sesli komutlar için", granted(Manifest.permission.RECORD_AUDIO)) { launcher.launch(Manifest.permission.RECORD_AUDIO) }
            PermRow("Rehber", "Kişileri adıyla bulmak için (okuma)", granted(Manifest.permission.READ_CONTACTS)) { launcher.launch(Manifest.permission.READ_CONTACTS) }
            PermRow("Telefon araması", "Onayınızdan sonra aramayı doğrudan başlatmak için", granted(Manifest.permission.CALL_PHONE)) { launcher.launch(Manifest.permission.CALL_PHONE) }
            if (Build.VERSION.SDK_INT >= 33) PermRow("Bildirimler", "Hatırlatma ve güncelleme bildirimleri", granted(Manifest.permission.POST_NOTIFICATIONS)) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            PermRow("Erişilebilirlik (SARI Ekran Asistanı)", "Ekran okuma, onaylı dokunma, WhatsApp gönderimi", SariAccessibilityService.isEnabled(ctx)) {
                ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PermRow("Kullanım erişimi", "En çok kullanılan uygulamaları göstermek için", vm.app.phone.hasUsageAccess()) { vm.app.phone.openSettings("kullanim") }
            PermRow("Bilinmeyen uygulama yükleme", "Güncellemeleri kurabilmek için", vm.app.updater.canInstall()) { vm.app.updater.openInstallPermission() }
            OutlinedButton(onClick = { refresh++ }) { Text("Durumu yenile") }
        }
    }
    Panel {
        Text("Xiaomi / HyperOS notları", fontWeight = FontWeight.SemiBold)
        Note("1) Erişilebilirlik izni gri görünüyorsa: Ayarlar > Uygulamalar > SARI > ⋮ > \"Kısıtlanmış ayarlara izin ver\".\n2) Pil tasarrufu: SARI için \"Kısıtlama yok\".\n3) Otomatik başlatma: açık (otomasyonlar ve güncelleme kontrolü için).\n4) Ekranı okutmak için: okutmak istediğiniz uygulamadayken erişilebilirlik düğmesine/hareketine dokunun, SARI açılır ve ekranı hatırlar.")
        OutlinedButton(onClick = { vm.app.phone.openSettings("uygulama") }) { Text("SARI uygulama bilgisi") }
    }
    Panel {
        Text("Yetki seviyeleri", fontWeight = FontWeight.SemiBold)
        Note("Seviye 1 – Serbest: uygulama açma, bilgi gösterme, araştırma, telefon durumu.\nSeviye 2 – Onaylı: mesaj, arama, ekrana dokunma, ekranı Gemini'ye gönderme, eşleştirme kaydı. Sesli \"evet\" veya ekrandaki Onayla.\nSeviye 3 – Yüksek güvenlik: toplu silme vb. Sesli onay kabul edilmez; ONAYLIYORUM yazılmalı.\nGemini'nin önerdiği hiçbir işlem doğrudan çalışmaz; aynı doğrulama ve onaydan geçer. Finansal işlem, root ve güvenlik ayarı değiştirme bu sürümde yoktur.")
    }
}

@Composable
private fun key(k: Any, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

@Composable
private fun PermRow(title: String, why: String, ok: Boolean, onGrant: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Note(why)
        }
        if (ok) Text("Verildi", color = MaterialTheme.colorScheme.primary) else OutlinedButton(onClick = onGrant) { Text("İzin ver") }
    }
}

// ---------------------------------------------------------------- Cihaz
@Composable
private fun DevicePage(vm: MainViewModel) {
    listOf("genel", "ram", "depolama", "pil", "isi", "ekran", "ag", "uygulamalar").forEach { t ->
        val (title, items) = remember(t) { vm.app.phone.topic(t) }
        Panel {
            Text(title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            items.forEach { InfoLine(it.label, it.value) }
        }
    }
}

// ---------------------------------------------------------------- Guncelleme
@Composable
private fun UpdatePage(vm: MainViewModel) {
    val u = vm.app.updater
    val st by u.state.collectAsState()
    val scope = rememberCoroutineScope()
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    Panel {
        InfoLine("Yüklü sürüm", "${BuildConfig.VERSION_NAME} (kod ${BuildConfig.VERSION_CODE})")
        InfoLine("Kaynak", "github.com/${BuildConfig.UPDATE_REPO}/releases")
        ToggleRow("Otomatik güncelleme kontrolü", remember(tick) { s.autoUpdateCheck }) { s.autoUpdateCheck = it }
        when (val x = st) {
            Updater.State.Idle -> Unit
            Updater.State.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
            Updater.State.UpToDate -> Text("SARI güncel.")
            is Updater.State.Available -> {
                Text("Yeni sürüm: ${x.r.tag}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                if (x.r.notes.isNotBlank()) Text(x.r.notes.take(1500), style = MaterialTheme.typography.bodySmall)
                Button(onClick = { scope.launch { u.download(x.r) } }) { Text("İndir (${x.r.apkSize / 1_048_576} MB)") }
            }
            is Updater.State.Downloading -> {
                Text("İndiriliyor… %${x.progress}")
                LinearProgressIndicator({ x.progress / 100f }, Modifier.fillMaxWidth())
            }
            is Updater.State.Ready -> {
                Text("İndirildi: ${x.r.tag}")
                if (!u.canInstall()) {
                    Note("Kurulum için SARI'ya \"bilinmeyen uygulamaları yükleme\" izni verin, sonra Kur'a basın.")
                    OutlinedButton(onClick = { u.openInstallPermission() }) { Text("İzni aç") }
                }
                Button(onClick = { u.install(x.file) }) { Text("Kur (üstüne güncelle)") }
                Note("Android kurulum onayını gösterir. Uygulama silinmeden güncellenir; API anahtarı, lisans ve hafıza korunur.")
            }
            is Updater.State.Error -> Text(x.msg, color = MaterialTheme.colorScheme.error)
        }
        OutlinedButton(onClick = { scope.launch { u.check() } }) { Text("Şimdi kontrol et") }
    }
}

// ---------------------------------------------------------------- Kayitlar
@Composable
private fun LogsPage(vm: MainViewModel) {
    val dao = vm.app.db.dao()
    val logs by dao.logsFlow().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("dd.MM HH:mm:ss", Locale("tr")) }
    OutlinedButton(onClick = { scope.launch { dao.clearLogs() } }) { Text("Kayıtları temizle") }
    if (logs.isEmpty()) Note("Kayıt yok.")
    logs.forEach { l ->
        Column {
            Text("${fmt.format(Date(l.time))} · ${l.category}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(l.message, style = MaterialTheme.typography.bodySmall)
        }
    }
}

// ---------------------------------------------------------------- Tema / Hakkinda
@Composable
private fun ThemePage(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    val cur = remember(tick) { s.theme }
    Panel {
        listOf("dark" to "Koyu (siyah-altın)", "light" to "Açık", "system" to "Sistem").forEach { (k, t) ->
            Row(Modifier.fillMaxWidth().clickable { s.theme = k }, verticalAlignment = Alignment.CenterVertically) { RadioButton(cur == k, { s.theme = k }); Text(t) }
        }
    }
}

@Composable
private fun AboutPage() {
    Panel {
        Text("SARI AI MOBILE PRO", fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
        InfoLine("Tasarımcı", "ERHAN YAMAN")
        InfoLine("Sürüm", BuildConfig.VERSION_NAME)
        InfoLine("Yapay zekâ", "Google Gemini API (kullanıcının kendi anahtarı)")
        Spacer(Modifier.height(4.dp))
        Note("Gizlilik: Sohbet, hafıza ve eşleştirmeler yalnızca bu telefonda (yerel veritabanı) tutulur. Gemini'ye yalnızca sizin mesajınız ve gerekli bağlam gönderilir; ekran görüntüsü her seferinde ayrıca onayınızla gönderilir. Bilgisayar bağlantısı gerekmez.")
    }
}
