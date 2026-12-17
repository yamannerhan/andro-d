package com.erhanyaman.sari.ui

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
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
fun GoldSlider(v: Float, on: (Float) -> Unit, modifier: Modifier = Modifier, range: ClosedFloatingPointRange<Float> = 0f..1f) = Slider(v, on, modifier, valueRange = range, colors = SliderDefaults.colors(
    thumbColor = Color.White, activeTrackColor = Gold, inactiveTrackColor = Color(0xFF2E2B27)))

@Composable
fun OutlineButton(t: String, onClick: () -> Unit) {
    Box(Modifier.background(Color(0xFF1E170C), RoundedCornerShape(16.dp)).border(1.5.dp, Color(0xFF6B5225), RoundedCornerShape(16.dp))
        .clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 14.dp)) {
        Text(t.uppercase(Locale("tr")), color = Gold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 4.sp, fontSize = 15.sp)
    }
}

@Composable
fun QualityOption(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.Top) {
        RadioButton(selected, onClick, colors = RadioButtonDefaults.colors(selectedColor = Gold, unselectedColor = Color(0xFF55524D)))
        Spacer(Modifier.width(10.dp))
        Column { Body(title); Hint(desc) }
    }
}

@Composable
fun VoicePicker(selected: String, onPick: (String) -> Unit) {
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
fun ChipEditDialog(vm: MainViewModel, chip: Chip, onDone: () -> Unit) {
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
                CharacterImageControls(vm, chip)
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
        Hint("Bir ad ver, 30 doğal sesten birini seç ve nasıl konuşacağını yaz. Oluşturduğun çip, çip panelinde diğerlerinin yanında görünür.")
        OutlinedTextField(name, { name = it.take(10) }, Modifier.fillMaxWidth(), label = { Text("Ad (2–10 harf)") }, singleLine = true)
        VoicePicker(voice) { voice = it }
        OutlinedTextField(persona, { persona = it }, Modifier.fillMaxWidth(), label = { Text("Karakter (ör. sakin, bilge bir dede gibi konuş)") }, minLines = 3)
        if (err.isNotBlank()) Text(err, color = Color(0xFFFF8A80))
        Button(onClick = { val e = app.chips.add(name, voice, persona); if (e != null) err = e else onDone() }) { Text("Çipi oluştur") }
    }
}

@Composable
fun KeyDialog(vm: MainViewModel, onDone: () -> Unit) {
    val app = vm.app
    var key by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDone,
        containerColor = CardFill,
        title = { Text("Yapay zekâ anahtarı") },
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
    SectionLabel("Dinleme")
    Panel {
        SwitchLine("Otomatik dinle (bas-konuş yok)", remember(tick) { s.autoListen }) { s.autoListen = it }
        SwitchLine("Hızlı cevap modu", remember(tick) { s.fastVoice }) { s.fastVoice = it; vm.app.voice.restartForChip() }
        Hint("Açıkken sesli konuşmada cevap, sen susar susmaz gelir. Kapalıysa sesli konuşmada da seçtiğin yapay zekâ (ör. ChatGPT) düşünür; bu biraz gecikme ekler.")
        Hint("Açıkken uygulama açılınca EROAİ kendiliğinden dinlemeye başlar; konuşman yeterli.")
        Text("Mikrofon hassasiyeti", color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val g = remember(tick) { s.micGain }
            GoldSlider(g, { s.micGain = it }, Modifier.weight(1f).padding(horizontal = 10.dp), 1f..4f)
            Text("x${"%.1f".format(g)}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }
        Hint("Varsayılan x1,0 (en net). Seni zor duyuyorsa biraz artır. Bir sonraki konuşmada geçerli olur.")
        SwitchLine("Arka plan gürültü engelleyici", remember(tick) { s.noiseGate }) { s.noiseGate = it }
        Hint("Yalnızca çok gürültülü ortamda aç. Kapalıyken sesin işlenmeden gider ve sözlerin daha doğru anlaşılır.")
    }
    SectionLabel("Karakter geçiş sesleri")
    Panel {
        Text("Geçiş / giriş sesi seviyesi", color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val iv = remember(tick) { s.introVolume }
            GoldSlider(iv, { s.introVolume = it }, Modifier.weight(1f).padding(horizontal = 10.dp), 0f..1f)
            Text("%${(iv * 100).toInt()}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }
        Hint("Karakter değiştirirken çalan geçiş efektleri ve giriş sesleri. %0 yaparsan sessiz geçer.")
        SwitchLine("Özel günlerde açılış müziği", remember(tick) { s.openingMusic }) { s.openingMusic = it }
        Hint("Noel, yılbaşı, bayramlar, 23 Nisan gibi günlerde uygulama açılırken kısa bir müzik çalar (seviyesi yukarıdaki ayara uyar).")
    }
    SectionLabel("Fon müziği")
    Panel {
        SwitchLine("Hikâyede fon müziği", remember(tick) { s.storyMusic }) { s.storyMusic = it; if (!it) vm.app.music.stopBackground() }
        Text("Fon müziği sesi", color = Color.White)
        Row(verticalAlignment = Alignment.CenterVertically) {
            val fv = remember(tick) { s.storyMusicVolume }
            GoldSlider(fv, { s.storyMusicVolume = it; vm.app.music.backgroundVolume(it) }, Modifier.weight(1f).padding(horizontal = 10.dp), 0f..0.6f)
            Text("%${(fv * 100).toInt()}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }
        Hint("Varsayılan %10. Fon çalarken ana ekranda karakter adının altında da kısma çubuğu çıkar.")
    }
    SectionLabel("Bildirimler")
    Panel {
        SwitchLine("Anlık duyurular (uygulama kapalıyken de)", remember(tick) { s.instantPush }) {
            s.instantPush = it
            if (it) com.erhanyaman.sari.data.PushService.start(vm.app) else com.erhanyaman.sari.data.PushService.stop(vm.app)
        }
        Hint("Açıkken yöneticinin gönderdiği duyurular saniyeler içinde gelir. Bildirim çubuğunda küçük, sessiz bir \"EROAİ\" simgesi durur. Kapalıyken en geç 15 dakikada gelir.")
    }
    SectionLabel("DELİ karakteri")
    Panel {
        SwitchLine("DELİ ses efektleri (korna, tren, kahkaha…)", remember(tick) { s.deliSfx }) { s.deliSfx = it }
        SwitchLine("DELİ ekran efektleri", remember(tick) { s.deliScreenFx }) { s.deliScreenFx = it }
        Hint("Efektler konuşmanın arasına sıraya girer, konuşmayı kesmez. Ne sıklıkla çalacağını DELİ'nin ilk açılış sorusunda seçebilirsin.")
    }
    SectionLabel("Mesajlar ve aramalar")
    Panel {
        SwitchLine("Gelen mesajları sesli söyle", remember(tick) { s.announceMessages }) { s.announceMessages = it }
        Hint("Konuşma açıkken yeni WhatsApp/SMS mesajını okur. Söylenen mesaj bir daha söylenmez. \"Mesajlarımı oku\", \"cevapsız aramalar var mı\" diye de sorabilirsin.")
        SwitchLine("Gelen aramaları otomatik yanıtla", remember(tick) { s.autoAnswer }) { s.autoAnswer = it }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val sec = remember(tick) { s.autoAnswerSeconds }
            Text("Yanıtlama gecikmesi", color = Color.White, modifier = Modifier.weight(1f))
            listOf(3, 5, 10, 15).forEach { v ->
                Text("$v sn", color = if (sec == v) Color.Black else Gold, fontSize = 13.sp, modifier = Modifier.padding(2.dp)
                    .background(if (sec == v) Gold else Color.Transparent, RoundedCornerShape(10.dp)).clickable { s.autoAnswerSeconds = v }.padding(horizontal = 8.dp, vertical = 5.dp))
            }
        }
        Hint("Aramada sesli asistan kendiliğinden susar, arama bitince devam eder; cevapsız arama olduysa söyler.")
    }
    SectionLabel("Ortam sesi (ambiyans)")
    Panel {
        SwitchLine("Karaktere göre ortam sesi/müziği", remember(tick) { s.ambienceOn }) { s.ambienceOn = it; if (it) vm.app.ambience.playForChip(vm.app.chips.active.value.id) else vm.app.ambience.stop() }
        Row(verticalAlignment = Alignment.CenterVertically) {
            val v = remember(tick) { s.ambienceVolume }
            GoldSlider(v, { s.ambienceVolume = it; vm.app.ambience.refresh() }, Modifier.weight(1f).padding(horizontal = 10.dp), 0f..1f)
            Text("%${(v * 100).toInt()}", color = TextDim, fontFamily = FontFamily.Monospace, fontSize = 18.sp)
        }
        Hint("Falcıda mistik müzik, Dede'de şömine çıtırtısı (hikâyenin konusuna göre orman, deniz, gece, yağmur), Çocukta neşeli melodi, Sporcuda ritim çalar. Asistan konuşurken kendiliğinden kısılır.")
        SwitchLine("Açılışta sesli karşılama", remember(tick) { s.startupGreeting }) { s.startupGreeting = it }
        SwitchLine("Karakter değişince selam versin", remember(tick) { s.greetOnSwitch }) { s.greetOnSwitch = it }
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
        Hint(if (ignoring) "EROAİ pil kısıtlamasından muaf. Arka planda konuşma kesilmemeli." else "Telefon, pil tasarrufu için EROAİ'yi arka planda durdurabilir. Muaf tutmak için aşağıdaki düğmeye bas.")
        if (!ignoring) OutlineButton("Kısıtlamayı kaldır") {
            runCatching { ctx.startActivity(Intent(AndroidSettings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}"))) }
            ignoring = pm.isIgnoringBatteryOptimizations(ctx.packageName)
        }
    }
    Panel {
        Body("Xiaomi / HyperOS")
        Hint("1) Otomatik başlatma: EROAİ için açık.\n2) Pil tasarrufu: \"Kısıtlama yok\".\n3) Son uygulamalar ekranında EROAİ kartını aşağı çekip kilitle.")
        OutlineButton("Otomatik başlatma") {
            val i = Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"))
            runCatching { ctx.startActivity(i) }.onFailure { vm.app.phone.openSettings("uygulama") }
        }
        OutlineButton("Uygulama bilgisi") { vm.app.phone.openSettings("uygulama") }
    }
    Panel {
        Body("Samsung")
        Hint("Ayarlar › Pil › Arka plan kullanım sınırları › Hiç uyutulmayan uygulamalar listesine EROAİ'yi ekle.")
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
        Hint("Doğal sesler konuşulan dili kendisi algılar; burada asistanın hangi dilde cevap vereceğini seçersin.")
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
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "about")
    val glow by inf.animateFloat(0.5f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(1800), androidx.compose.animation.core.RepeatMode.Reverse), label = "g")
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.erhanyaman.sari.R.drawable.erhan_logo), "EROAİ",
            Modifier.size(190.dp).graphicsLayer { scaleX = 0.96f + 0.04f * glow; scaleY = 0.96f + 0.04f * glow; alpha = 0.85f + 0.15f * glow })
        Text("Kişisel Yapay Zekâ Asistanın", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Text("Sürüm ${BuildConfig.VERSION_NAME} · Tasarım: ERHAN YAMAN", color = Gold, fontSize = 13.sp)
    }
    Panel {
        Text("EROAİ nedir?", color = Gold, fontWeight = FontWeight.Black, fontSize = 18.sp)
        Body("Telefonunda yaşayan, seni tanıyan, seninle gerçek bir insan gibi konuşan yapay zekâ ekibin. Sorarsın; anında, doğal sesiyle cevap verir. Söylersin; telefonunu senin yerine yönetir.")
    }
    listOf(
        "🎙️" to ("Gerçek insan gibi ses" to "Bas-konuş yok. Konuşman yeterli; ERHAN dinler, anlar, doğal ve sıcak bir sesle cevap verir. Seni net duyar, telefon seslerini karıştırmaz."),
        "🎭" to ("${ChipDefaults.ALL.size} uzman karakter" to ChipDefaults.ALL.joinToString(" · ") { it.name } + ". Her birinin kendi sesi, tarzı, hafızası ve uzmanlığı var. Dede gibi dede, falcı gibi falcı, koç gibi koç."),
        "📱" to ("Telefonun kontrolü sende" to "\"Şu şarkıyı aç\", \"YouTube'da şunu bul\", \"notlara yaz\", \"mesajlarımı oku\", \"beni kim aradı\"… ERHAN ekranı okur, bulur, dokunur ve yapar."),
        "🧠" to ("Seni tanır, unutmaz" to "Adını, hitabını, hedeflerini bilir. Her karakter kaldığınız yerden devam eder; kilonu, derslerini, ilişkini, gelişimini takip eder."),
        "⚡" to ("Hızlı ve kesintisiz" to "Yazdığın mesaja cevap kelime kelime akarak gelir. Hikâyeler yarıda kesilmez; masal baştan sona anlatılır."),
        "🔒" to ("Güvenli ve gizli" to "Hassas bilgilerin telefonunda şifreli saklanır. Mesaj gönderme, arama ve ödeme gibi işlemler senin onayın olmadan yapılmaz. Lisanslar dijital imzayla korunur."),
        "🔄" to ("Hep güncel" to "Yeni özellikler geldiğinde ERHAN haber verir; tek dokunuşla güncellenir."),
    ).forEach { (icon, tt) ->
        Row(Modifier.fillMaxWidth().background(CardFill, RoundedCornerShape(18.dp)).border(1.dp, Gold.copy(alpha = 0.25f + 0.25f * glow), RoundedCornerShape(18.dp)).padding(14.dp),
            verticalAlignment = Alignment.Top) {
            Text(icon, fontSize = 28.sp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(tt.first, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                Text(tt.second, color = Color(0xFFCFC6CB), fontSize = 14.sp, lineHeight = 20.sp)
            }
        }
    }
    Panel {
        Text("Teknoloji", color = Gold, fontWeight = FontWeight.Bold)
        Hint("Konuşma zekâsı ve doğal sesler: yeni nesil canlı ses yapay zekâsı. İsteğe göre ChatGPT ve Claude beyin olarak seçilebilir. Arayüz: Jetpack Compose. Lisans imzası: Ed25519.")
    }
    Text("EROAİ · Senin asistanın, senin dilinde. 👑", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold, textAlign = androidx.compose.ui.text.style.TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
}

@Composable
fun InfoLine(k: String, v: String) {
    Row {
        Text("$k: ", color = TextDim, fontSize = 15.sp)
        Text(v, color = Color(0xFFEDE9E1), fontSize = 15.sp)
    }
}


/** Karakter gorseli: galeriden HD gorsel sec, Gemini ile HD uret veya varsayilana don. */
@Composable
fun CharacterImageControls(vm: MainViewModel, chip: Chip) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        uri?.let { u ->
            runCatching { ctx.contentResolver.openInputStream(u)?.use { it.readBytes() } }.getOrNull()?.let { b ->
                if (android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size) != null) { CharacterImages.save(ctx, chip.id, b); msg = "Görsel güncellendi." } else msg = "Görsel okunamadı."
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Karakter görseli", color = Color.White, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextButton(onClick = { pick.launch("image/*") }) { Text("Galeriden seç", color = Gold) }
            if (com.erhanyaman.sari.util.FeatureFlags.IMAGE_GENERATION) TextButton(enabled = !busy, onClick = {
                busy = true; msg = "HD görsel üretiliyor…"
                scope.launch {
                    msg = try {
                        val (img, txt) = vm.app.gemini.generateImage(CharacterImages.prompt(chip.id, chip.name, chip.title))
                        if (img != null) { CharacterImages.save(ctx, chip.id, img); vm.app.inbox.message("dosya", "${chip.name} için yeni HD görsel oluşturuldu"); "HD görsel oluşturuldu." }
                        else "Görsel üretilmedi. ${txt.take(120)}"
                    } catch (e: Exception) { "Üretilemedi: ${e.message} (Görsel üretimi ücretsiz katmanında kapalı olabilir.)" }
                    busy = false
                }
            }) { Text("Gemini ile HD üret", color = Gold) }
        }
        if (CharacterImages.hasCustom(ctx, chip.id)) TextButton(onClick = { CharacterImages.clear(ctx, chip.id); msg = "Varsayılan görsele dönüldü." }) { Text("Varsayılan görsel", color = TextDim) }
        if (msg.isNotBlank()) Text(msg, color = TextDim, fontSize = 12.sp)
    }
}
