package com.erhanyaman.sari.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Sms
import androidx.compose.material.icons.outlined.Redeem
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.data.InboxItem
import com.erhanyaman.sari.live.Chip
import com.erhanyaman.sari.live.LiveState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

private val GoldWarm = Color(0xFFF7B548)
private val GreenOn = Color(0xFF22C55E)
private val RedOff = Color(0xFFE5484D)

fun chipTags(c: Chip): String = when (c.id) {
    "erhan" -> "Genel • Araştırma • Telefon • Yazılım"
    "lina" -> "Dil • Telaffuz • Gramer • Pratik"
    "dede" -> "Hikâye • Tarih • Nasihat • Hayat Bilgeliği"
    "diyetisyen" -> "Beslenme • Kalori • Kilo • Sağlıklı Yaşam"
    "falci" -> "Fal • Tarot • Rüya • Sembol"
    "ogretmen" -> "Ders • Soru Çözümü • Sınav • Ödev"
    "cocuk" -> "Oyun • Bilmece • Şaka • Sohbet"
    "sporcu" -> "Fitness • Program • Koşu • Takip"
    "doktor" -> "Sağlık • Belirti • İlaç • İlk Yardım"
    "avukat" -> "Hukuk • Sözleşme • Haklar • Dilekçe"
    else -> c.subtitle.ifBlank { c.title }
}

fun chipGreeting(c: Chip, user: String): String = when (c.id) {
    "dede" -> "Gel bakalım torunum, bugün ne konuşalım? İstersen sana güzel bir hikâye anlatayım, tarihi bir olayı paylaşayım ya da hayatla ilgili bir nasihat vereyim."
    "lina" -> "Merhaba $user! Bugün hangi dili konuşalım? İstersen kısa bir dersle başlayalım."
    "cocuk" -> "Merhaba abi! Hihi, benimle bilmece oynar mısın? Çok güzel oyunlar biliyorum!"
    "erhan" -> "Merhaba $user, senin için ne yapabilirim? Soru sor, bir uygulama aç ya da birlikte araştıralım."
    else -> "Merhaba $user, ben ${c.name}. ${c.title} olarak sana nasıl yardımcı olabilirim?"
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreenV2(vm: MainViewModel, nav: Nav, activity: MainActivity) {
    val app = vm.app
    val ctx = LocalContext.current
    val chip by app.chips.active.collectAsState()
    val state by app.voice.state.collectAsState()
    val level by app.voice.level.collectAsState()
    val lines by app.voice.lines.collectAsState()
    val err by app.voice.error.collectAsState()
    val micOn by app.voice.micOn.collectAsState()
    val soundOn by app.voice.soundOn.collectAsState()
    val inbox by app.inbox.items.collectAsState()
    val msgs by remember(chip.id) { app.db.dao().messagesFlow(chip.id) }.collectAsState(initial = emptyList())
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var panel by remember { mutableStateOf<String?>(null) }
    var quickSwitch by remember { mutableStateOf(false) }
    var input by rememberSaveable { mutableStateOf("") }
    val active = state != LiveState.OFF && state != LiveState.ERROR
    val ring = Color(chip.color)
    // Bas-konus yok: ana ekran acilinca dinleme kendiliginden baslar
    LaunchedEffect(Unit) {
        if (app.settings.autoListen && !app.voice.active && app.gemini.apiKey != null) { kotlinx.coroutines.delay(300); activity.startVoice() }
    }
    val offerState by app.feed.updateOffer.collectAsState()
    LaunchedEffect(Unit) { runCatching { app.feed.checkUpdate() } }
    val offer = offerState
    offer?.let { r ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { app.updater.snooze(); app.feed.updateOffer.value = null },
            containerColor = CardFill,
            title = { Text("Yeni güncelleme: ${r.tag.removePrefix("v")}", color = Color.White) },
            text = { Text((r.notes.ifBlank { "Hata düzeltmeleri ve iyileştirmeler." }).take(600), color = Color(0xFFDAD2D6)) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { app.feed.updateOffer.value = null; nav.go("page:update"); scope.launch { app.updater.download(r) } }) { Text("Güncelle", color = Gold) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { app.updater.snooze(); app.feed.updateOffer.value = null }) { Text("Sonra hatırlat", color = TextDim) } },
        )
    }

    fun sendBytes(b: ByteArray) { if (app.voice.active) app.voice.sendImage(b, "Bu görüntüye bak ve kısaca ne gördüğünü anlat.") else vm.analyzeImage(b) }
    // Tam cozunurluklu kamera (fal icin net goruntu)
    var falKind by remember { mutableStateOf<String?>(null) }
    val photoFile = remember { java.io.File(ctx.cacheDir, "images").apply { mkdirs() }.let { java.io.File(it, "cekim.jpg") } }
    val photoUri = remember { androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", photoFile) }
    fun sendPhoto(b: android.graphics.Bitmap) {
        val k = falKind ?: if (chip.id == "falci") "auto" else null; falKind = null
        val bytes = jpeg(b, 1280)
        if (k == null) sendBytes(bytes)
        else if (app.voice.active) app.voice.sendImage(bytes, com.erhanyaman.sari.live.FalPrompt.of(k))
        else vm.analyzeImage(bytes, com.erhanyaman.sari.live.FalPrompt.of(k))
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) runCatching { BitmapFactory.decodeFile(photoFile.absolutePath) }.getOrNull()?.let { sendPhoto(it) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u ->
        u?.let { uri -> runCatching { ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()?.let { sendPhoto(it) } }
    }
    val filePick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { u -> u?.let { vm.analyzeFileToChat(ctx, it) } }
    val photoReq by app.tools.photoRequest.collectAsState()
    photoReq?.let { kind ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { app.tools.photoRequest.value = null },
            containerColor = CardFill,
            title = { Text(when (kind) { "kahve" -> "☕ Fincanının fotoğrafı"; "el" -> "✋ Avuç içinin fotoğrafı"; else -> "📷 Fotoğraf" }, color = Color.White) },
            text = { Text(when (kind) { "kahve" -> "Fincanın içini yukarıdan, aydınlık bir yerde çek."; "el" -> "Avuç içini açık ve düz tut, iyi ışıkta çek."; else -> "Kamerayla çek ya da galeriden seç." }, color = Color(0xFFDAD2D6)) },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { falKind = kind; app.tools.photoRequest.value = null; camera.launch(photoUri) }) { Text("📷 Kamera", color = Gold) } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { falKind = kind; app.tools.photoRequest.value = null; gallery.launch("image/*") }) { Text("🖼 Galeri", color = Gold) } },
        )
    }
    fun send() {
        val t = input.trim(); if (t.isEmpty()) return; input = ""
        com.erhanyaman.sari.live.Switcher.match(t, app.chips.chips.value, chip.id)?.let { vm.selectCharacter(it); return }
        // Yazilan mesaj: hizli yazili cevap (akarak gelir); sesli oturum dinlemeye devam eder
        if (app.voice.active && app.voice.state.value == LiveState.SPEAKING) app.voice.stopSpeaking()
        vm.sendChat(t)
    }

    ModalNavigationDrawer(drawerState = drawer, drawerContent = { AppDrawer(vm, nav) { scope.launch { drawer.close() } } }) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black)) {
            val heroH = maxHeight * 0.64f
            val screenW = maxWidth
            // --- HD karakter + canli hareket ---
            val hero = heroImage(chip.id)
            val t = rememberInfiniteTransition(label = "alive")
            val ph by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "ph")
            val fast by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(700, easing = LinearEasing)), label = "fast")
            val speaking = state == LiveState.SPEAKING
            val userTalking = state == LiveState.LISTENING && level > 0.12f
            val anim = Modifier.graphicsLayer {
                val breathe = 1f + 0.012f * (0.5f + 0.5f * sin(ph))
                val talk = if (speaking) level * 0.018f else 0f
                scaleX = breathe + talk; scaleY = breathe + talk
                rotationZ = 0.35f * sin(ph * 0.5f)
                translationY = (if (speaking) sin(fast) * level * 5f else 0f) + (if (userTalking) sin(ph * 3f) * 3f else 0f)
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.35f)
            }
            if (hero != null && hero.width >= 600) {
                Image(hero, chip.name, Modifier.fillMaxWidth().height(heroH).then(anim), contentScale = ContentScale.Crop, alignment = Alignment.TopCenter)
            } else {
                Box(Modifier.fillMaxWidth().height(heroH), contentAlignment = Alignment.Center) {
                    Backdrop()
                    Orb(state, level, ring, app.settings.highQuality, Modifier.size(screenW * 0.92f))
                    Portrait(chip, Modifier.size(screenW * 0.62f).then(anim).border(3.dp, ring, CircleShape))
                }
            }
            // Isik ve karartma
            Box(Modifier.fillMaxWidth().height(heroH).background(Brush.verticalGradient(0f to Color.Black.copy(alpha = 0.55f), 0.16f to Color.Transparent, 0.6f to Color.Transparent, 1f to Color.Black)))
            if (speaking) Box(Modifier.fillMaxWidth().height(heroH).background(Brush.radialGradient(listOf(GoldWarm.copy(alpha = 0.10f + level * 0.15f), Color.Transparent))))
            if (app.settings.ambienceOn || chip.id == "falci") AmbientFx(chip.id, ring, Modifier.fillMaxWidth().height(heroH))

            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
                // --- Ust cubuk ---
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    SmallTopIcon(Icons.Filled.Menu, "Menü", 0) { scope.launch { drawer.open() } }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Crown(GoldWarm, Modifier.size(44.dp, 26.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Waveform(0.6f, Color(0xFFFF2D55), Modifier.size(34.dp, 22.dp), bars = 9)
                            Text("ERHAN AI", fontSize = 30.sp, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                style = TextStyle(brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFFFE3B0), GoldWarm))), modifier = Modifier.padding(horizontal = 6.dp))
                            Waveform(0.6f, Color(0xFFFF2D55), Modifier.size(34.dp, 22.dp), bars = 9)
                        }
                        Text("Kişisel Yapay Zeka Asistanın", color = Color.White, fontSize = 13.sp)
                    }
                    SmallTopIcon(Icons.Outlined.NotificationsNone, "Bildirimler", inbox.count { it.box == "bildirim" && !it.read }) { panel = "bildirim"; app.inbox.markRead("bildirim") }
                    Spacer(Modifier.width(6.dp))
                    SmallTopIcon(Icons.Outlined.MailOutline, "Mesajlar", inbox.count { it.box == "mesaj" && !it.read }) { panel = "mesaj"; app.inbox.markRead("mesaj") }
                }
                Spacer(Modifier.weight(1f))
                // --- Isim plakasi + uzmanlik ---
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(Modifier.shadow(16.dp, RoundedCornerShape(40.dp), spotColor = GoldWarm, ambientColor = GoldWarm)
                        .background(Brush.verticalGradient(listOf(Color(0xFF3A2410), Color(0xFF120A04))), RoundedCornerShape(40.dp))
                        .border(1.8.dp, GoldWarm, RoundedCornerShape(40.dp)).clip(RoundedCornerShape(40.dp))
                        .clickable { nav.go("profiles") }.padding(horizontal = 26.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("❧", color = GoldWarm, fontSize = 22.sp)
                        Text(chip.name, fontSize = 34.sp, fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp),
                            style = TextStyle(brush = Brush.verticalGradient(listOf(Color(0xFFFFF1C8), GoldWarm, Color(0xFFB8741A)))))
                        Text("☙", color = GoldWarm, fontSize = 22.sp)
                    }
                    Box(Modifier.padding(top = 6.dp).background(Color(0xCC120A04), RoundedCornerShape(20.dp)).border(1.4.dp, GoldWarm, RoundedCornerShape(20.dp))
                        .padding(horizontal = 16.dp, vertical = 6.dp)) {
                        Text(chipTags(chip), color = Color.White, fontSize = 14.sp)
                    }
                }
                // --- Cam sohbet karti ---
                val last = msgs.lastOrNull()
                val cardText = when {
                    err.isNotBlank() && !active -> err
                    vm.chatBusy && vm.streaming.isNotBlank() -> vm.streaming
                    vm.chatBusy -> "${chip.name} yazıyor…"
                    last != null && last.role == "sari" && vm.lastTypedAt > 0 && last.time >= vm.lastTypedAt && System.currentTimeMillis() - last.time < 180_000 -> last.text
                    active && lines.isNotEmpty() -> lines.last().let { (if (it.user) "Sen: " else "") + it.text }
                    last != null && last.role == "sari" && System.currentTimeMillis() - last.time < 20 * 60_000 -> last.text
                    else -> chipGreeting(chip, app.settings.userName)
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
                    .shadow(14.dp, RoundedCornerShape(26.dp), spotColor = GoldWarm, ambientColor = GoldWarm)
                    .background(Brush.verticalGradient(listOf(Color(0xCC2A1A0C), Color(0xE60E0804))), RoundedCornerShape(26.dp))
                    .border(1.6.dp, Brush.horizontalGradient(listOf(GoldWarm, Color(0xFFFFE3B0), GoldWarm)), RoundedCornerShape(26.dp))
                    .clip(RoundedCornerShape(26.dp)).clickable { nav.go("chat") }.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Waveform(if (speaking) level.coerceAtLeast(0.3f) else 0.35f, GoldWarm, Modifier.size(44.dp, 40.dp), bars = 9)
                    Spacer(Modifier.width(10.dp))
                    Text(cardText, color = if (err.isNotBlank() && !active) Color(0xFFFF9A8A) else Color.White, fontSize = 16.5.sp, lineHeight = 22.sp,
                        modifier = Modifier.weight(1f).heightIn(max = 130.dp).verticalScroll(rememberScrollState()))
                }
                // --- Dalga cizgisi ---
                Waveform(if (active) level.coerceAtLeast(0.15f) else 0.12f, GoldWarm, Modifier.fillMaxWidth().height(34.dp).padding(horizontal = 40.dp), bars = 61)
                // --- Hizli karakter seridi ---
                androidx.compose.animation.AnimatedVisibility(quickSwitch) {
                    val all by app.chips.chips.collectAsState()
                    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp).background(Color(0xE6120B08), RoundedCornerShape(24.dp))
                        .border(1.dp, GoldWarm.copy(alpha = 0.6f), RoundedCornerShape(24.dp)).padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
                        items(all.size) { i ->
                            val c = all[i]
                            val sel = c.id == chip.id
                            Column(Modifier.width(56.dp).clip(RoundedCornerShape(12.dp)).clickable {
                                quickSwitch = false
                                vm.selectCharacter(c)
                            }, horizontalAlignment = Alignment.CenterHorizontally) {
                                Box {
                                    Portrait(c, Modifier.size(46.dp).border(if (sel) 2.dp else 0.8.dp, if (sel) Color(c.color) else Color(0x66FFFFFF), CircleShape))
                                    if (c.premium && !vm.canUse(c)) Text("👑", fontSize = 11.sp, modifier = Modifier.align(Alignment.TopEnd))
                                }
                                Text(c.name.substringBefore(' '), color = if (sel) Color(c.color) else Color.White, fontSize = 9.5.sp, maxLines = 1)
                            }
                        }
                    }
                }
                // --- Mesaj kutusu ---
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).height(58.dp)
                    .background(Color(0xE6120B08), RoundedCornerShape(30.dp)).border(1.5.dp, Brush.horizontalGradient(listOf(GoldWarm.copy(alpha = 0.6f), GoldWarm, GoldWarm.copy(alpha = 0.6f))), RoundedCornerShape(30.dp))
                    .padding(start = 8.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Hizli karakter/ses degistirme: kucuk amblem, dokununca karakter seridi acilir
                    Box(Modifier.size(42.dp).border(1.6.dp, ring, CircleShape).clip(CircleShape).clickable { quickSwitch = !quickSwitch }, contentAlignment = Alignment.Center) {
                        Portrait(chip, Modifier.fillMaxSize())
                    }
                    Box(Modifier.padding(horizontal = 8.dp).width(1.dp).fillMaxHeight(0.6f).background(Color(0x55FFFFFF)))
                    Box(Modifier.weight(1f)) {
                        if (input.isEmpty()) Text("Mesajını yaz...", color = Color(0xFF9C9690), fontSize = 16.sp)
                        BasicTextField(input, { input = it }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 16.sp), cursorBrush = SolidColor(GoldWarm),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }), modifier = Modifier.fillMaxWidth())
                    }
                    SmallIcon(Icons.Outlined.Image, "Fotoğraf") { gallery.launch("image/*") }
                    SmallIcon(Icons.Outlined.PhotoCamera, "Kamera") { camera.launch(photoUri) }
                    if (com.erhanyaman.sari.util.FeatureFlags.FILE_TOOLS) SmallIcon(Icons.Outlined.Description, "Dosya") { filePick.launch("*/*") }
                    Box(Modifier.size(42.dp).border(1.6.dp, GoldWarm, CircleShape).clip(CircleShape).clickable { send() }, contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Gönder", tint = GoldWarm, modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Icon(Icons.Outlined.Settings, "Ayarlar", tint = Color(0xFFDCD3C8), modifier = Modifier.size(38.dp).clip(CircleShape).clickable { nav.go("settings") }.padding(8.dp))
                }
                // --- Kontrol cubugu: Mikrofon / Konusma / Ses (bagimsiz) ---
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp).height(100.dp)
                    .shadow(16.dp, RoundedCornerShape(50.dp), spotColor = GoldWarm, ambientColor = GoldWarm)
                    .background(Brush.verticalGradient(listOf(Color(0xE61C120A), Color(0xF00A0604))), RoundedCornerShape(50.dp))
                    .border(1.5.dp, GoldWarm.copy(alpha = 0.8f), RoundedCornerShape(50.dp)).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    ToggleControl(if (micOn) Icons.Filled.Mic else Icons.Filled.MicOff, "Mikrofon", micOn) { app.voice.setMic(!micOn) }
                    Waveform(if (active && micOn) level else 0.08f, GoldWarm, Modifier.weight(1f).height(40.dp), bars = 15)
                    Box(Modifier.size(84.dp).shadow(20.dp, CircleShape, spotColor = GoldWarm, ambientColor = GoldWarm)
                        .background(Brush.radialGradient(listOf(Color(0xFF3A2410), Color(0xFF0C0703))), CircleShape)
                        .border(2.5.dp, GoldWarm, CircleShape).padding(6.dp).border(1.dp, GoldWarm.copy(alpha = 0.6f), CircleShape).clip(CircleShape)
                        .combinedClickable(onClick = {
                            when {
                                !app.voice.active -> activity.startVoice()
                                speaking -> app.voice.stopSpeaking()
                                else -> app.voice.stop()
                            }
                        }, onLongClick = { app.voice.stop() }), contentAlignment = Alignment.Center) {
                        if (speaking) Icon(Icons.Filled.Stop, "Konuşmayı durdur", tint = GoldWarm, modifier = Modifier.size(38.dp))
                        else if (active) Waveform(level.coerceAtLeast(0.25f), GoldWarm, Modifier.size(52.dp, 40.dp), bars = 7)
                        else Icon(Icons.Filled.Mic, "Dinlemeyi başlat", tint = GoldWarm, modifier = Modifier.size(38.dp))
                    }
                    Waveform(if (speaking && soundOn) level else 0.08f, GoldWarm, Modifier.weight(1f).height(40.dp), bars = 15)
                    ToggleControl(if (soundOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, "Ses", soundOn) { app.voice.setSound(!soundOn) }
                }
                Text(when { !active -> "Dinleme kapalı · başlatmak için dokun"; speaking -> "Konuşuyor · susturmak için dokun"; state == LiveState.CONNECTING -> "Bağlanıyor…"; else -> "Dinliyorum · konuşman yeterli" },
                    color = Color(0xFFB9AE9F), fontSize = 11.sp, modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp), textAlign = TextAlign.Center)
            }
            panel?.let { box -> InboxPanel(vm, box, nav) { panel = null } }
        }
    }
}

@Composable
private fun SmallTopIcon(icon: ImageVector, desc: String, count: Int, onClick: () -> Unit) {
    Box {
        Box(Modifier.size(38.dp).background(Color(0x66000000), CircleShape).border(0.8.dp, Color(0x55FFFFFF), CircleShape).clip(CircleShape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center) { Icon(icon, desc, tint = Color.White, modifier = Modifier.size(20.dp)) }
        if (count > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(16.dp).background(Color(0xFFE5243B), CircleShape),
            contentAlignment = Alignment.Center) { Text(if (count > 9) "9+" else "$count", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun RoundIcon(icon: ImageVector, desc: String, onClick: () -> Unit) {
    Box(Modifier.size(50.dp).background(Color(0x99120A04), CircleShape).border(1.6.dp, GoldWarm, CircleShape).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, desc, tint = Color.White, modifier = Modifier.size(28.dp))
    }
}

@Composable
private fun BadgeIcon(icon: ImageVector, desc: String, count: Int, onClick: () -> Unit) {
    Box {
        RoundIcon(icon, desc, onClick)
        if (count > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-2).dp).size(20.dp).background(Color(0xFFE5243B), CircleShape).border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center) { Text(if (count > 9) "9+" else "$count", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun SmallIcon(icon: ImageVector, desc: String, onClick: () -> Unit) =
    Icon(icon, desc, tint = Color.White, modifier = Modifier.size(42.dp).clip(CircleShape).clickable(onClick = onClick).padding(9.dp))

@Composable
private fun ToggleControl(icon: ImageVector, label: String, on: Boolean, onClick: () -> Unit) {
    Column(Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        val c = if (on) GreenOn else RedOff
        Box(Modifier.size(46.dp).background(c.copy(alpha = 0.22f), CircleShape).border(1.6.dp, c, CircleShape), contentAlignment = Alignment.Center) {
            Icon(icon, label, tint = c, modifier = Modifier.size(26.dp))
        }
        Text(label, color = Color.White, fontSize = 12.sp)
        Text(if (on) "Açık" else "Kapalı", color = c, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun InboxPanel(vm: MainViewModel, box: String, nav: Nav, onDismiss: () -> Unit) {
    val app = vm.app
    val items by app.inbox.items.collectAsState()
    val list = items.filter { it.box == box }
    val fmt = remember { SimpleDateFormat("d MMM HH:mm", Locale("tr")) }
    Popup(alignment = Alignment.TopCenter, offset = IntOffset(0, 190), onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        Column(Modifier.fillMaxWidth(0.94f).heightIn(max = 520.dp).shadow(24.dp, RoundedCornerShape(22.dp), spotColor = GoldWarm)
            .background(Color(0xF2100A06), RoundedCornerShape(22.dp)).border(1.5.dp, GoldWarm, RoundedCornerShape(22.dp)).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (box == "mesaj") "Mesajlar ve Güncellemeler" else "Bildirimler", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.weight(1f))
                if (list.isNotEmpty()) TextButton(onClick = { app.inbox.clear(box) }) { Text("Temizle", color = GoldWarm) }
            }
            HorizontalDivider(color = Color(0x44F7B548))
            if (list.isEmpty()) Text(if (box == "mesaj") "Yeni mesaj yok." else "Yeni bildirim yok.", color = Color(0xFFB9AE9F), modifier = Modifier.padding(vertical = 18.dp))
            Column(Modifier.verticalScroll(rememberScrollState())) {
                list.forEach { it -> InboxRow(it, fmt) { action ->
                    onDismiss()
                    when (action) { "update" -> nav.go("page:update"); "chat" -> nav.go("chat"); "premium" -> nav.go("page:license") }
                } }
            }
        }
    }
}

@Composable
private fun InboxRow(it: InboxItem, fmt: SimpleDateFormat, onAction: (String) -> Unit) {
    val (emoji, col) = when (it.kind) {
        "guncelleme" -> "⬆️" to GoldWarm; "hata" -> "⚠️" to RedOff; "baglanti" -> "🔗" to GreenOn; "indirme" -> "⬇️" to Color(0xFF38BDF8)
        "dosya" -> "📄" to Color(0xFFB9A8FF); "premium" -> "👑" to GoldWarm; "tamam" -> "✅" to GreenOn; else -> "🔔" to Color.White
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.Top) {
        Text(emoji, fontSize = 20.sp, modifier = Modifier.padding(end = 10.dp, top = 2.dp))
        Column(Modifier.weight(1f)) {
            Text(it.title, color = col, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            if (it.body.isNotBlank()) Text(it.body, color = Color(0xFFDDD5CC), fontSize = 13.sp, maxLines = 6)
            Text(fmt.format(Date(it.time)), color = Color(0xFF8E857B), fontSize = 11.sp)
        }
        if (it.action.isNotBlank()) TextButton(onClick = { onAction(it.action) }) {
            Text(when (it.action) { "update" -> "Güncelle"; "premium" -> "İncele"; else -> "Aç" }, color = GoldWarm, fontWeight = FontWeight.Bold)
        }
    }
    HorizontalDivider(color = Color(0x22FFFFFF))
}

@Composable
private fun AppDrawer(vm: MainViewModel, nav: Nav, close: () -> Unit) {
    val chip by vm.app.chips.active.collectAsState()
    ModalDrawerSheet(drawerContainerColor = Color(0xFF0B0705), modifier = Modifier.width(300.dp)) {
        Column(Modifier.fillMaxHeight().verticalScroll(rememberScrollState()).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                Portrait(chip, Modifier.size(54.dp).border(2.dp, Color(chip.color), CircleShape))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("ERHAN AI", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp)
                    Text("${chip.name} · ${vm.app.brain.engineName}", color = GoldWarm, fontSize = 12.sp)
                }
            }
            val items = listOf(
                Triple(Icons.Outlined.Home, "Ana Sayfa", ""), Triple(Icons.Outlined.ChatBubbleOutline, "Sohbet", "chat"),
                Triple(Icons.Outlined.RecordVoiceOver, "Ses Profilleri", "profiles"), Triple(Icons.Outlined.SupportAgent, "Uzmanlar", "experts"),
                Triple(Icons.Outlined.FitnessCenter, "Spor & Diyet", "sport"), Triple(Icons.Outlined.Favorite, "Sağlık", "health"),
                Triple(Icons.Outlined.School, "Eğitim", "edu"), Triple(Icons.Outlined.Celebration, "Eğlence", "fun"),
                Triple(Icons.Outlined.Sms, "Mesajlar ve Aramalar", "page:phonelog"),
                Triple(Icons.Outlined.Insights, "İlerleme Takibi", "page:progress"),
                Triple(Icons.Outlined.Redeem, "Promosyon Kodu", "page:promo"),
                Triple(Icons.Outlined.Alarm, "Hatırlatıcı", "page:auto"), Triple(Icons.Outlined.PhoneAndroid, "Telefon Kontrolü ve Otomasyon", "page:phone"),
                Triple(Icons.Outlined.Extension, "Yapay Zeka Bağlantıları", "connections"), Triple(Icons.Outlined.Palette, "Tema & Profil", "theme"),
                Triple(Icons.Outlined.Settings, "Ayarlar", "settings"), Triple(Icons.Outlined.Info, "Hakkında", "page:about"),
            )
            items.forEach { (icon, label, route) ->
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { close(); if (route.isNotBlank()) nav.go(route) }.padding(horizontal = 10.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(icon, null, tint = GoldWarm, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.width(16.dp))
                    Text(label, color = Color.White, fontSize = 16.sp)
                }
            }
        }
    }
}
