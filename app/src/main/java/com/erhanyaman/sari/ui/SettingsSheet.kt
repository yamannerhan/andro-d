package com.erhanyaman.sari.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SmartToy
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.BuildConfig
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.live.Chip
import com.erhanyaman.sari.live.ChipDefaults
import com.erhanyaman.sari.live.Voices
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SectionLabel(t: String) = Text(t.uppercase(Locale("tr")), color = Gold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
    letterSpacing = 6.sp, fontSize = 15.sp, modifier = Modifier.padding(start = 6.dp, top = 14.dp, bottom = 2.dp))

@Composable
fun Body(t: String) = Text(t, color = Color(0xFFF2EEE6), fontSize = 19.sp)

@Composable
fun Hint(t: String) = Text(t, color = TextDim, fontSize = 16.sp, lineHeight = 21.sp)

@Composable
fun GoldSwitch(v: Boolean, on: (Boolean) -> Unit) = Switch(v, on, colors = SwitchDefaults.colors(
    checkedTrackColor = Gold, checkedThumbColor = Color.White, uncheckedTrackColor = Color(0xFF2E2B27), uncheckedThumbColor = Color.White, uncheckedBorderColor = Color.Transparent))

@Composable
fun SwitchLine(title: String, v: Boolean, on: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color(0xFFF2EEE6), fontSize = 19.sp, modifier = Modifier.weight(1f).padding(end = 10.dp))
        GoldSwitch(v, on)
    }
}

@Composable
fun GoldSlider(v: Float, on: (Float) -> Unit, modifier: Modifier = Modifier) = Slider(v, on, modifier, colors = SliderDefaults.colors(
    thumbColor = Color.White, activeTrackColor = Gold, inactiveTrackColor = Color(0xFF2E2B27)))

@Composable
private fun OutlineButton(t: String, onClick: () -> Unit) {
    Box(Modifier.background(Color(0xFF1E170C), RoundedCornerShape(16.dp)).border(1.5.dp, Color(0xFF6B5225), RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 14.dp)) {
        Text(t.uppercase(Locale("tr")), color = Gold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, fontSize = 15.sp)
    }
}

private data class Item(val id: String, val title: String, val icon: ImageVector)

private val items = listOf(
    Item("history", "Sohbet geçmişi", Icons.Outlined.History),
    Item("sound", "Ses ve titreşim", Icons.AutoMirrored.Outlined.VolumeUp),
    Item("background", "Arka planda çalışma", Icons.Outlined.BatteryChargingFull),
    Item("lang", "Dil", Icons.Outlined.Language),
    Item("perms", "İzinler", Icons.Outlined.Security),
    Item("memory", "Hafıza", Icons.Outlined.Psychology),
    Item("story", "Hikâye modu", Icons.Outlined.Book),
    Item("apps", "Uygulamalar", Icons.Outlined.Apps),
    Item("groups", "WhatsApp grupları ve kişiler", Icons.Outlined.Groups),
    Item("auto", "Otomasyonlar", Icons.Outlined.AutoMode),
    Item("device", "Cihaz bilgisi", Icons.Outlined.PhoneAndroid),
    Item("license", "Lisans", Icons.Outlined.Key),
    Item("update", "Güncelleme", Icons.Outlined.SystemUpdate),
    Item("logs", "Kayıtlar", Icons.AutoMirrored.Outlined.ListAlt),
    Item("about", "Hakkında ve teşekkürler", Icons.Outlined.Info),
)

@Composable
fun SettingsSheet(vm: MainViewModel, activity: MainActivity, onClose: () -> Unit) {
    var page by remember { mutableStateOf<String?>(null) }
    val p = page
    if (p != null) {
        val title = when (p) { "create" -> "Kendi çipini oluştur"; "gemini" -> "Gemini anahtarı"; else -> items.firstOrNull { it.id == p }?.title ?: "" }
        SubPageScaffold(title, onBack = { page = null }) {
            when (p) {
                "history" -> HistoryPage(vm)
                "sound" -> SoundPage(vm)
                "background" -> BackgroundPage(vm)
                "lang" -> LanguagePage(vm)
                "perms" -> PermissionsPage(vm, activity)
                "memory" -> MemoryPage(vm)
                "story" -> StoryPage(vm)
                "apps" -> Box(Modifier.height(640.dp)) { AppsScreen(vm) }
                "groups" -> GroupsPage(vm)
                "auto" -> AutomationPage(vm)
                "device" -> DevicePage(vm)
                "license" -> LicensePage(vm)
                "update" -> UpdatePage(vm)
                "logs" -> LogsPage(vm)
                "create" -> CreateChipPage(vm) { page = null }
                "gemini" -> GeminiPage(vm)
                else -> AboutPage()
            }
        }
        return
    }
    BackHandler { onClose() }
    val app = vm.app
    val tick by app.settings.changes.collectAsState()
    val chips by app.chips.chips.collectAsState()
    val lic by app.license.status.collectAsState()
    var editing by remember { mutableStateOf<Chip?>(null) }
    var keyDialog by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Black).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text("Ayarlar", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
            Box(Modifier.align(Alignment.CenterEnd).background(Color(0xFF1A1816), RoundedCornerShape(30.dp)).border(1.dp, Color(0xFF2E2B27), RoundedCornerShape(30.dp))
                .clickable { onClose() }.padding(horizontal = 22.dp, vertical = 12.dp)) {
                Text("Bitti", color = Gold, fontSize = 21.sp)
            }
        }
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Kendi cipini olustur
            Row(Modifier.fillMaxWidth().background(CardFill, RoundedCornerShape(26.dp)).border(1.dp, CardBorder, RoundedCornerShape(26.dp))
                .clickable { page = "create" }.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Memory, null, tint = Gold, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(16.dp))
                Text("Kendi çipini oluştur", color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f))
                Box(Modifier.border(1.5.dp, Gold, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("HEDİYE", color = Gold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 13.sp)
                }
                Icon(Icons.Filled.ChevronRight, null, tint = TextDim, modifier = Modifier.padding(start = 8.dp))
            }

            SectionLabel("Dinleme")
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.RecordVoiceOver, null, tint = Gold, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(14.dp))
                    Text("Yalnız adını söyleyince cevap ver", color = Color.White, fontSize = 19.sp, modifier = Modifier.weight(1f))
                    GoldSwitch(remember(tick) { app.settings.nameOnly }) { app.settings.nameOnly = it }
                }
                val n = app.chips.active.collectAsState().value.name
                Hint("Açıkken $n yalnız adını duyunca cevap verir, ör. \"$n, saat kaç?\". Cevabından sonraki birkaç saniye adsız da dinler. Yazdıklarına her zaman cevap verir.")
            }

            SectionLabel("Çipler")
            Panel {
                chips.forEach { c ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(12.dp).background(Color(c.color), CircleShape))
                        Spacer(Modifier.width(22.dp))
                        Column(Modifier.weight(1f)) {
                            Text(c.name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 6.sp)
                            Text(Voices.find(c.voice)?.let { "${it.id} · ${it.desc}" } ?: c.voice, color = TextDim, fontSize = 13.sp)
                        }
                        Box(Modifier.size(52.dp).background(Color(c.color).copy(alpha = 0.16f), CircleShape).clickable { editing = c }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Edit, "Düzenle", tint = Color(c.color))
                        }
                    }
                }
                Hint("Her çipe 2–10 harflik bir ad ver; asistan kendini o adla tanıtır. Sesini ve karakterini de buradan değiştirebilirsin.")
            }

            SectionLabel("Gemini anahtarı")
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val k = remember(tick, keyDialog) { app.gemini.apiKey }
                    Text(if (k == null) "Girilmedi" else "•".repeat(13) + k.takeLast(4), color = Color(0xFFE8E4DC), fontSize = 20.sp,
                        fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    OutlineButton("Değiştir") { keyDialog = true }
                }
                Hint("Anahtar yalnızca bu telefonun Anahtar Deposu'nda saklanır. Canlı ses modeli: ${remember(tick) { app.settings.liveModel }}")
            }

            SectionLabel("Görüntü kalitesi")
            Panel {
                val hq = remember(tick) { app.settings.highQuality }
                QualityOption("Yüksek kalite", "Halka ve sahneler bütün ışıltısıyla, en akıcı hâliyle çizilir.", hq) { app.settings.highQuality = true }
                QualityOption("Performans", "Telefon ısınıyor ya da kasıyorsa seç: halkanın ışıltısı sadeleşir, saniyede 30 kare çizilir, daha az pil harcar.", !hq) { app.settings.highQuality = false }
            }

            SectionLabel("Lisans")
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (lic.valid) "Etkin · ${lic.tier}" else "Etkin değil", color = if (lic.valid) Gold else Color(0xFFFF8A80), fontSize = 19.sp)
                        Hint(lic.text)
                    }
                    OutlineButton("Aç") { page = "license" }
                }
            }

            Column(Modifier.fillMaxWidth().background(CardFill, RoundedCornerShape(26.dp)).border(1.dp, CardBorder, RoundedCornerShape(26.dp)).padding(vertical = 6.dp)) {
                items.forEachIndexed { i, it ->
                    Row(Modifier.fillMaxWidth().clickable { page = it.id }.padding(horizontal = 22.dp, vertical = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(it.icon, null, tint = Gold, modifier = Modifier.size(30.dp))
                        Spacer(Modifier.width(22.dp))
                        Text(it.title, color = Color.White, fontSize = 20.sp, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.ChevronRight, null, tint = TextDim)
                    }
                    if (i < items.lastIndex) HorizontalDivider(Modifier.padding(start = 74.dp), color = Color(0xFF2A2620))
                }
            }
            Spacer(Modifier.height(40.dp))
        }
    }
    editing?.let { c -> ChipEditDialog(vm, c) { editing = null } }
    if (keyDialog) KeyDialog(vm) { keyDialog = false }
}

@Composable
private fun QualityOption(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        RadioButton(selected, onClick, colors = RadioButtonDefaults.colors(selectedColor = Gold, unselectedColor = Color(0xFF55524D)))
        Spacer(Modifier.width(10.dp))
        Column { Body(title); Hint(desc) }
    }
}

@Composable
private fun VoicePicker(selected: String, onPick: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(Modifier.fillMaxWidth().background(Color(0xFF1C1915), RoundedCornerShape(14.dp)).clickable { open = true }.padding(14.dp)) {
            Text("Ses: " + (Voices.find(selected)?.let { "${it.id} · ${it.desc}" } ?: selected), color = Color.White, modifier = Modifier.weight(1f))
            Icon(Icons.Filled.ChevronRight, null, tint = TextDim)
        }
        DropdownMenu(open, { open = false }) {
            Voices.ALL.forEach { v -> DropdownMenuItem(text = { Text("${v.id} · ${v.desc}") }, onClick = { onPick(v.id); open = false }) }
        }
    }
}

@Composable
private fun ChipEditDialog(vm: MainViewModel, chip: Chip, onDone: () -> Unit) {
    val app = vm.app
    var name by remember { mutableStateOf(chip.name) }
    var voice by remember { mutableStateOf(chip.voice) }
    var persona by remember { mutableStateOf(chip.persona) }
    var err by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = CardFill,
        title = { Text("Çipi düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it.take(10) }, label = { Text("Ad (2–10 harf)") }, singleLine = true)
                VoicePicker(voice) { voice = it }
                OutlinedTextField(persona, { persona = it }, label = { Text("Karakter / konuşma tarzı") }, minLines = 3, maxLines = 6)
                if (err.isNotBlank()) Text(err, color = Color(0xFFFF8A80))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (chip.builtin) TextButton(onClick = { app.chips.resetBuiltin(chip.id); onDone(); if (app.chips.active.value.id == chip.id) app.voice.restartForChip() }) { Text("Varsayılana dön", color = TextDim) }
                    else TextButton(onClick = { app.chips.delete(chip.id); onDone() }) { Text("Çipi sil", color = Color(0xFFFF8A80)) }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val e = app.chips.update(chip.copy(name = name, voice = voice, persona = persona))
                if (e != null) err = e else {
                    onDone()
                    if (app.chips.active.value.id == chip.id) app.voice.restartForChip()
                }
            }) { Text("Kaydet") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Vazgeç", color = Gold) } },
    )
}

@Composable
fun CreateChipPage(vm: MainViewModel, onDone: () -> Unit) {
    val app = vm.app
    var name by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf("Puck") }
    var persona by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Panel {
        Body("Kendi asistan karakterini tasarla")
        Hint("Bir ad ver, 30 doğal Gemini sesinden birini seç ve nasıl konuşacağını yaz. Oluşturduğun çip, çip panelinde diğerlerinin yanında görünür.")
        OutlinedTextField(name, { name = it.take(10) }, Modifier.fillMaxWidth(), label = { Text("Ad (2–10 harf)") }, singleLine = true)
        VoicePicker(voice) { voice = it }
        OutlinedTextField(persona, { persona = it }, Modifier.fillMaxWidth(), label = { Text("Karakter (ör. sakin, bilge bir dede gibi konuş)") }, minLines = 3)
        if (err.isNotBlank()) Text(err, color = Color(0xFFFF8A80))
        Button(onClick = { val e = app.chips.add(name, voice, persona); if (e != null) err = e else onDone() }) { Text("Çipi oluştur") }
    }
}

@Composable
private fun KeyDialog(vm: MainViewModel, onDone: () -> Unit) {
    val app = vm.app
    var key by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = CardFill,
        title = { Text("Gemini anahtarı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(key, { key = it.trim() }, label = { Text("API anahtarı") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                Hint("aistudio.google.com/apikey adresinden ücretsiz alabilirsin. Kaydetmeden önce gerçek bir bağlantı testi yapılır.")
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold)
                if (msg.isNotBlank()) Text(msg)
            }
        },
        confirmButton = {
            Button(enabled = key.length > 20 && !busy, onClick = {
                busy = true
                scope.launch {
                    msg = try {
                        app.gemini.test(key)
                        app.gemini.apiKey = key
                        app.settings.liveModel = com.erhanyaman.sari.util.Settings.DEFAULT_LIVE_MODEL
                        busy = false
                        onDone()
                        if (app.voice.active) app.voice.restartForChip()
                        ""
                    } catch (e: Exception) { busy = false; "Anahtar doğrulanamadı: ${e.message}" }
                }
            }) { Text("Test et ve kaydet") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Vazgeç", color = Gold) } },
    )
}

// ---------------------------------------------------------------- Alt sayfalar
@Composable
fun SoundPage(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    SectionLabel("Asistanın sesi")
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Outlined.VolumeOff, null, tint = TextDim)
            val v = remember(tick) { s.assistantVolume }
            GoldSlider(v, { s.assistantVolume = it; vm.app.voice.refreshVolume() }, Modifier.weight(1f).padding(horizontal = 10.dp))
            Text("%${(v * 100).toInt()}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }
        Hint("Asistan konuşurken araya girmek yalnızca kulaklıkta olur; hoparlörde o konuşurken mikrofon dinlemez.")
    }
    SectionLabel("Arka plan")
    Panel {
        SwitchLine("Arka planda dinlemeye devam et", remember(tick) { s.backgroundListen }) { s.backgroundListen = it }
        Hint("Açıkken ekranı kilitlesen ya da başka uygulamaya geçsen de konuşma sürer. Kapalıyken uygulamadan çıkınca dinleme durur, geri dönünce kendiliğinden açılır.")
        SwitchLine("Bildirimde konuşmayı göster", remember(tick) { s.notifTranscript }) { s.notifTranscript = it }
        Hint("Konuşma sürerken bildirimde ve kilit ekranında durumu ve son sözü görünür. Kapalıyken bildirimde yalnızca çipin adı görünür.")
        Hint("Telefon arka planda konuşmayı kesiyorsa (Xiaomi, Samsung): Ayarlar › Arka planda çalışma.")
    }
    SectionLabel("Ses efektleri")
    Panel {
        SwitchLine("Açılış, düşünme, onay ve hata sesleri", remember(tick) { s.sfxOn }) { s.sfxOn = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.AutoMirrored.Outlined.VolumeUp, null, tint = TextDim)
            val v = remember(tick) { s.sfxVolume }
            GoldSlider(v, { s.sfxVolume = it }, Modifier.weight(1f).padding(horizontal = 10.dp))
            Text("%${(v * 100).toInt()}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }
        SwitchLine("Arka planda çipin uğultusu", remember(tick) { s.humOn }) { s.humOn = it }
        SwitchLine("Düşünme sesi", remember(tick) { s.thinkingSound }) { s.thinkingSound = it }
        Hint("Her çipin kendi ses seti var. Düşünme sesi, asistan düşünürken ve bağlanırken çalar.")
    }
    SectionLabel("Titreşim")
    Panel { SwitchLine("Dokunuşlarda ve konuşma başlarken hafif titreşim", remember(tick) { s.haptics }) { s.haptics = it } }
}

@Composable
fun BackgroundPage(vm: MainViewModel) {
    val ctx = LocalContext.current
    val pm = ctx.getSystemService(PowerManager::class.java)
    var ignoring by remember { mutableStateOf(pm.isIgnoringBatteryOptimizations(ctx.packageName)) }
    Panel {
        Body("Pil optimizasyonu")
        Hint(if (ignoring) "ERHANAİ pil kısıtlamasından muaf. Arka planda konuşma kesilmemeli." else "Telefon, pil tasarrufu için ERHANAİ'yi arka planda durdurabilir. Muaf tutmak için aşağıdaki düğmeye bas.")
        if (!ignoring) OutlineButton("Kısıtlamayı kaldır") {
            runCatching { ctx.startActivity(Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))) }
            ignoring = pm.isIgnoringBatteryOptimizations(ctx.packageName)
        }
    }
    Panel {
        Body("Xiaomi / HyperOS")
        Hint("1) Otomatik başlatma: ERHANAİ için açık.\n2) Pil tasarrufu: \"Kısıtlama yok\".\n3) Son uygulamalar ekranında ERHANAİ kartını aşağı çekip kilitle.")
        OutlineButton("Otomatik başlatma") {
            val i = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
            runCatching { ctx.startActivity(i) }.onFailure { vm.app.phone.openSettings("uygulama") }
        }
        OutlineButton("Uygulama bilgisi") { vm.app.phone.openSettings("uygulama") }
    }
    Panel {
        Body("Samsung")
        Hint("Ayarlar › Pil › Arka plan kullanım sınırları › Hiç uyutulmayan uygulamalar listesine ERHANAİ'yi ekle.")
    }
}

@Composable
fun LanguagePage(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    val cur = remember(tick) { s.replyLanguage }
    Panel {
        Body("Asistanın konuşma dili")
        listOf("tr" to "Türkçe", "en" to "English").forEach { (k, t) ->
            Row(Modifier.fillMaxWidth().clickable { s.replyLanguage = k; vm.app.voice.restartForChip() }, verticalAlignment = Alignment.CenterVertically) {
                RadioButton(cur == k, { s.replyLanguage = k; vm.app.voice.restartForChip() }, colors = RadioButtonDefaults.colors(selectedColor = Gold))
                Body(t)
            }
        }
        Hint("Gemini'nin doğal sesleri konuşulan dili kendisi algılar; burada asistanın hangi dilde cevap vereceğini seçersin.")
    }
}

@Composable
fun StoryPage(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    Panel {
        SwitchLine("Hikâye modu", remember(tick) { s.storyMode }) { s.storyMode = it; vm.app.voice.restartForChip() }
        Hint("Açıkken çip, istediğinde uzun ve sürükleyici hikâyeler anlatır; karakterlere farklı ses tonları verir. \"Bana uyumadan önce kısa bir macera anlat\" demen yeterli.")
    }
}

@Composable
fun HistoryPage(vm: MainViewModel) {
    val dao = vm.app.db.dao()
    val msgs by dao.messagesFlow().collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    OutlineButton("Geçmişi temizle") { scope.launch { dao.clearMessages() } }
    if (msgs.isEmpty()) Hint("Henüz konuşma yok.")
    msgs.takeLast(300).reversed().forEach { m ->
        Column(Modifier.fillMaxWidth().background(if (m.role == "user") Color(0xFF14120F) else CardFill, RoundedCornerShape(18.dp)).padding(14.dp)) {
            Text((if (m.role == "user") "Sen" else "Asistan") + " · " + fmt.format(Date(m.time)), color = Gold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text(m.text, color = Color(0xFFEDE9E1), fontSize = 16.sp)
        }
    }
}

@Composable
fun InboxPage(vm: MainViewModel) {
    val logs by vm.app.db.dao().logsFlow().collectAsState(initial = emptyList())
    SectionLabel("Güncelleme")
    UpdatePage(vm)
    SectionLabel("Son olaylar")
    val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    val shown = logs.filter { it.category in setOf("komut", "guncelleme", "canli") }.take(40)
    if (shown.isEmpty()) Hint("Yeni mesaj yok.")
    shown.forEach { l ->
        Column(Modifier.fillMaxWidth().background(CardFill, RoundedCornerShape(18.dp)).padding(14.dp)) {
            Text(fmt.format(Date(l.time)), color = Gold, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            Text(l.message, color = Color(0xFFEDE9E1), fontSize = 15.sp)
        }
    }
}

@Composable
fun AboutPage() {
    Panel {
        Text("ERHANAİ", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Black, letterSpacing = 8.sp)
        Body("Tasarım: ERHAN YAMAN")
        Hint("Sürüm ${BuildConfig.VERSION_NAME}")
        Hint("Çipler: ${ChipDefaults.ALL.joinToString { it.name }} ve senin oluşturdukların.")
    }
    Panel {
        Body("Teşekkürler")
        Hint("Doğal sesler ve konuşma zekâsı: Google Gemini Live API (native audio, Chirp 3 HD sesleri).\nLisans imzası: BouncyCastle (Ed25519).\nArayüz: Jetpack Compose.")
    }
    Panel {
        Body("Gizlilik")
        Hint("Konuşma sesi yalnızca mikrofon açıkken Gemini'ye gider. Sohbet geçmişi, hafıza ve eşleştirmeler yalnızca bu telefonda tutulur. Ekran görüntüsü ve fotoğraf yalnızca sen gönderdiğinde paylaşılır.")
    }
}

@Composable
fun InfoLine(k: String, v: String) {
    Row {
        Text("$k: ", color = TextDim, fontSize = 15.sp)
        Text(v, color = Color(0xFFEDE9E1), fontSize = 15.sp)
    }
}
