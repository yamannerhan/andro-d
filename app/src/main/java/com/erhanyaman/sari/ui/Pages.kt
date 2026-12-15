package com.erhanyaman.sari.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color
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

@Composable
fun Panel(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .neon(Gold, 20.dp, glow = false)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
fun Note(t: String) = Text(t, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

// ---------------------------------------------------------------- Lisans
@Composable
fun LicensePage(vm: MainViewModel) {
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
        Note("Lisans anahtarı imzalıdır ve güvenli lisans sunucusundan doğrulanır. Pro ve Sınırsız lisanslar Premium karakterleri açar.")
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
}

// ---------------------------------------------------------------- Gemini
@Composable
fun GeminiPage(vm: MainViewModel) {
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
        Note("Canlı ses modeli: ${app.settings.liveModel} (tek model, ücretsiz katman). Anahtarı aistudio.google.com/apikey adresinden alabilirsiniz. Anahtar kaynak koda yazılmaz; Android Keystore ile şifrelenmiş olarak yalnızca bu telefonda saklanır. Uyarı: Kişisel APK'da anahtar cihazda durduğundan, root yetkisi olan biri cihazdan çıkarabilir. Anahtarınızı başkasıyla paylaşmayın; Google AI Studio'da kullanım sınırı koyabilirsiniz.")
    }
}

@Composable
fun ToggleRow(title: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        Switch(value, onChange)
    }
}

// ---------------------------------------------------------------- Gruplar ve kisiler
@Composable
fun GroupsPage(vm: MainViewModel) {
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
        OutlinedTextField(gName, { gName = it }, Modifier.fillMaxWidth(), label = { Text("Kısa ad (örn. Grup 1)") }, singleLine = true)
        OutlinedTextField(gAlias, { gAlias = it }, Modifier.fillMaxWidth(), label = { Text("Diğer adlar (virgülle)") })
        Button(enabled = gName.isNotBlank() && gReal.isNotBlank(), onClick = {
            scope.launch {
                dao.upsertGroup((editingGroup ?: GroupAlias(sariName = "", realName = "")).copy(sariName = gName.trim(), realName = gReal.trim(), aliases = gAlias.trim()))
                gName = ""; gReal = ""; gAlias = ""; editingGroup = null
            }
        }) { Text(if (editingGroup != null) "Güncelle" else "Kaydet") }
        Note("Grup adı WhatsApp'taki adla birebir aynı olmalı. ERHAN AI aramada birebir eşleşmeyi doğrular; aynı adda birden fazla sohbet varsa otomatik seçim yapmaz.")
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
        OutlinedTextField(cName, { cName = it }, Modifier.fillMaxWidth(), label = { Text("Kısa ad (örn. Patron)") }, singleLine = true)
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
fun MemoryPage(vm: MainViewModel) {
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
    var wipe by remember { mutableStateOf(false) }
    var typed by remember { mutableStateOf("") }
    OutlinedButton(onClick = { wipe = true; typed = "" }) { Text("Tüm hafızayı sil (yüksek güvenlik)") }
    if (wipe) androidx.compose.material3.AlertDialog(
        onDismissRequest = { wipe = false },
        title = { Text("Seviye 3 – Yüksek güvenlik") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${notes.size} not ve tüm sohbet geçmişi kalıcı olarak silinecek. Geri alınamaz.")
                Text("Onaylamak için ONAYLIYORUM yazın:")
                OutlinedTextField(typed, { typed = it }, singleLine = true)
            }
        },
        confirmButton = {
            Button(enabled = typed.trim().equals("ONAYLIYORUM", true), onClick = {
                scope.launch { notes.forEach { dao.deleteNote(it) }; dao.clearMessages(); wipe = false }
            }) { Text("Sil") }
        },
        dismissButton = { TextButton(onClick = { wipe = false }) { Text("Vazgeç") } },
    )
}

// ---------------------------------------------------------------- Otomasyon
@Composable
fun AutomationPage(vm: MainViewModel) {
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
        Note("Otomasyonlar Android WorkManager ile çalışır; Android pil optimizasyonu nedeniyle birkaç dakika gecikebilir. Android 10+ arka plandan uygulama açmaya izin vermez, bu yüzden 'uygulama aç' otomasyonu dokununca açan bir bildirim gösterir. Xiaomi'de ERHAN AI için Pil tasarrufu > Kısıtlama yok ve Otomatik başlatma'yı açın.")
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
fun PermissionsPage(vm: MainViewModel, activity: MainActivity) {
    val ctx = LocalContext.current
    var refresh by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { refresh++ }
    fun granted(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED
    LaunchedEffect(Unit) { refresh++ }
    key(refresh) {
        Panel {
            Text("🎙 Sesli kurulum sihirbazı tüm izinleri sırayla açtırır: Menü > Ayarlar > İzinler'deki bu listeyi tek tek açmak yerine onu kullanabilirsin.", color = Gold, fontSize = 13.sp)
        }
        Panel {
            PermRow("Mikrofon", "Sesli komutlar için", granted(Manifest.permission.RECORD_AUDIO)) { launcher.launch(Manifest.permission.RECORD_AUDIO) }
            PermRow("Rehber", "Kişileri adıyla bulmak için (okuma)", granted(Manifest.permission.READ_CONTACTS)) { launcher.launch(Manifest.permission.READ_CONTACTS) }
            PermRow("Telefon araması", "Onayınızdan sonra aramayı doğrudan başlatmak için", granted(Manifest.permission.CALL_PHONE)) { launcher.launch(Manifest.permission.CALL_PHONE) }
            if (Build.VERSION.SDK_INT >= 33) PermRow("Bildirimler", "Hatırlatma ve güncelleme bildirimleri", granted(Manifest.permission.POST_NOTIFICATIONS)) { launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            PermRow("Pil kısıtlaması yok (arka planda çalışma)", "Arka planda dinleme, otomasyon ve uygulama kontrolü kesilmesin", (ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager).isIgnoringBatteryOptimizations(ctx.packageName)) {
                runCatching { ctx.startActivity(Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, android.net.Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PermRow("Erişilebilirlik (ERHAN AI Ekran Asistanı)", "Uygulamalara yazma, arama, kapatma, ekran okuma, WhatsApp gönderimi", SariAccessibilityService.isEnabled(ctx)) {
                ctx.startActivity(Intent(AndroidSettings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PermRow("Bildirim erişimi (mesajları okuma)", "Gelen WhatsApp/SMS mesajlarını sesli okuyabilmek için", com.erhanyaman.sari.phone.Incoming.hasListenerAccess(ctx)) {
                ctx.startActivity(Intent(AndroidSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            PermRow("Arama kaydı", "Cevapsız aramaları söyleyebilmek için", granted(Manifest.permission.READ_CALL_LOG)) { launcher.launch(Manifest.permission.READ_CALL_LOG) }
            PermRow("Telefon durumu", "Aramada asistanı duraklatmak için", granted(Manifest.permission.READ_PHONE_STATE)) { launcher.launch(Manifest.permission.READ_PHONE_STATE) }
            PermRow("Aramaları yanıtlama", "Gelen aramayı otomatik yanıtlamak için", granted(Manifest.permission.ANSWER_PHONE_CALLS)) { launcher.launch(Manifest.permission.ANSWER_PHONE_CALLS) }
            PermRow("Kullanım erişimi", "En çok kullanılan uygulamaları göstermek için", vm.app.phone.hasUsageAccess()) { vm.app.phone.openSettings("kullanim") }
            PermRow("Bilinmeyen uygulama yükleme", "Güncellemeleri kurabilmek için", vm.app.updater.canInstall()) { vm.app.updater.openInstallPermission() }
            OutlinedButton(onClick = { refresh++ }) { Text("Durumu yenile") }
        }
    }
    Panel {
        Text("Xiaomi / HyperOS notları", fontWeight = FontWeight.SemiBold)
        Note("1) Erişilebilirlik izni gri görünüyorsa: Ayarlar > Uygulamalar > ERHAN AI > ⋮ > \"Kısıtlanmış ayarlara izin ver\".\n2) Pil tasarrufu: ERHAN AI için \"Kısıtlama yok\".\n3) Otomatik başlatma: açık (otomasyonlar ve güncelleme kontrolü için).\n4) Ekranı okutmak için: okutmak istediğiniz uygulamadayken erişilebilirlik düğmesine/hareketine dokunun, ERHAN AI açılır ve ekranı hatırlar.")
        OutlinedButton(onClick = { vm.app.phone.openSettings("uygulama") }) { Text("ERHAN AI uygulama bilgisi") }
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
fun DevicePage(vm: MainViewModel) {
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
fun UpdatePage(vm: MainViewModel) {
    val u = vm.app.updater
    val st by u.state.collectAsState()
    val scope = rememberCoroutineScope()
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    Panel {
        InfoLine("Yüklü sürüm", "${BuildConfig.VERSION_NAME} (kod ${BuildConfig.VERSION_CODE})")
        ToggleRow("Otomatik güncelleme kontrolü", remember(tick) { s.autoUpdateCheck }) { s.autoUpdateCheck = it }
        Text("Güncelleme hatırlatma aralığı", color = Color.White)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(1 to "1 saat", 6 to "6 saat", 12 to "12 saat", 24 to "1 gün", 72 to "3 gün").forEach { (h, l) ->
                val sel = remember(tick) { s.updateRemindHours } == h
                Text(l, color = if (sel) Color.Black else Gold, fontSize = 13.sp,
                    modifier = Modifier.background(if (sel) Gold else Color.Transparent, RoundedCornerShape(10.dp)).border(1.dp, Gold, RoundedCornerShape(10.dp))
                        .clickable { s.updateRemindHours = h }.padding(horizontal = 8.dp, vertical = 6.dp))
            }
        }
        Note("Yeni sürüm kurulana kadar seçtiğin aralıkla hatırlatılır. İndirilen dosyanın boyutu, SHA-256 özeti, sürümü ve imzası doğrulanmadan kurulum yapılmaz.")
        when (val x = st) {
            Updater.State.Idle -> Unit
            Updater.State.Checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
            Updater.State.UpToDate -> Text("ERHAN AI güncel.")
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
                    Note("Kurulum için ERHAN AI'ye \"bilinmeyen uygulamaları yükleme\" izni verin, sonra Kur'a basın.")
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
fun LogsPage(vm: MainViewModel) {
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
fun ThemePage(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    val cur = remember(tick) { s.theme }
    Panel {
        listOf("dark" to "Koyu (siyah-altın)", "light" to "Açık", "system" to "Sistem").forEach { (k, t) ->
            Row(Modifier.fillMaxWidth().clickable { s.theme = k }, verticalAlignment = Alignment.CenterVertically) { RadioButton(cur == k, { s.theme = k }); Text(t) }
        }
    }
}

