package com.erhanyaman.sari.ui

import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.ContentCopy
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
import androidx.compose.material.icons.outlined.Radio
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.WorkspacePremium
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
    "deli" -> "Kahkaha • Şaka • Çılgınlık • Sürpriz"
    "furkan" -> "Aşk • İlişki • Sevgi • Çift"
    "fm" -> "Radyo • Müzik • Haber • Spor"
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
    val cfgTick by vm.app.settings.changes.collectAsState()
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
            val screenW = maxWidth
            val neon = Color(Themes.byId(app.settings.themeId).accent)
            val t = rememberInfiniteTransition(label = "alive")
            val ph by t.animateFloat(0f, 6.2832f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "ph")
            val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(26000, easing = LinearEasing)), label = "spin")
            val speaking = state == LiveState.SPEAKING
            val clip = androidx.compose.ui.platform.LocalClipboardManager.current
            // Tema arka plani (hareketli)
            HomeBackground(vm, Modifier.fillMaxSize())
            if (app.settings.ambienceOn || chip.id == "falci") AmbientFx(chip.id, ring, Modifier.fillMaxSize())

            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                // --- Ust cubuk: menu | taç + EROAİ | bildirim, mesaj ---
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    GlassCircle(Icons.Filled.Menu, "Menü", 0, neon) { scope.launch { drawer.open() } }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Crown(Color(0xFFFBBF24), Modifier.size(40.dp, 24.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Waveform(0.55f, neon, Modifier.size(30.dp, 22.dp), bars = 7)
                            BrandTitle(30.sp, neon, Modifier.padding(horizontal = 6.dp))
                            Waveform(0.55f, neon, Modifier.size(30.dp, 22.dp), bars = 7)
                        }
                        HomeTicker(vm, nav, neon)
                    }
                    val store = remember(cfgTick) { com.erhanyaman.sari.data.StoreConfig.parse(app.settings.storeConfig) }
                    if (store.whatsapp.isNotBlank()) { SupportChatButton(neon) { openWhatsApp(ctx, store.whatsapp, store.waText) }; Spacer(Modifier.width(6.dp)) }
                    GlassCircle(Icons.Outlined.NotificationsNone, "Bildirimler", inbox.count { it.box == "bildirim" && !it.read }, neon) { panel = "bildirim"; app.inbox.markRead("bildirim") }
                    Spacer(Modifier.width(6.dp))
                    GlassCircle(Icons.Outlined.MailOutline, "Mesajlar", inbox.count { it.box == "mesaj" && !it.read }, neon) { panel = "mesaj"; app.inbox.markRead("mesaj") }
                }
                // --- Karakter + HUD halkasi ---
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    val d = minOf(screenW * 0.95f, 420.dp)
                    if (app.settings.hudRing) HudRing(spin, neon, if (speaking) level else 0f, Modifier.size(d))
                    val anim = Modifier.graphicsLayer {
                        val br = if (app.settings.breathe) 1f + 0.015f * (0.5f + 0.5f * sin(ph)) else 1f
                        val talk = if (speaking) level * 0.03f else 0f
                        scaleX = br + talk; scaleY = br + talk
                    }
                    if (chip.id == "fm") FmRings(app, Modifier.size(d * 0.62f))
                    Box(Modifier.size(d * 0.62f).then(anim).shadow(30.dp, CircleShape, spotColor = ring, ambientColor = ring), contentAlignment = Alignment.Center) {
                        if (chip.id == "deli") DeliFace(level, speaking, Modifier.fillMaxSize().clip(CircleShape).clickable { nav.go("profiles") })
                        else Portrait(chip, Modifier.fillMaxSize().clip(CircleShape).clickable { nav.go("profiles") })
                    }
                }
                // --- Isim plakasi ---
                Row(Modifier.padding(top = 2.dp).shadow(14.dp, RoundedCornerShape(40.dp), spotColor = neon, ambientColor = neon)
                    .background(Color(0xE6040A14), RoundedCornerShape(40.dp)).border(2.dp, neon, RoundedCornerShape(40.dp)).clip(RoundedCornerShape(40.dp))
                    .clickable { nav.go("profiles") }.padding(horizontal = 30.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = neon, modifier = Modifier.size(28.dp))
                    Text(chip.name, fontSize = 34.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 22.dp),
                        style = TextStyle(brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFCBD5E1), Color(0xFF94A3B8)))))
                    Icon(Icons.AutoMirrored.Outlined.MenuBook, null, tint = neon, modifier = Modifier.size(28.dp))
                }
                if (chip.id == "fm") FmControls(vm, nav, neon)
                else Box(Modifier.padding(top = 8.dp).background(Color(0xCC040A14), RoundedCornerShape(24.dp)).border(1.6.dp, neon, RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 7.dp)) {
                    Text(chipTags(chip).replace("•", "·"), color = Color.White, fontSize = 15.sp)
                }
                // --- Buyuk dalga ---
                Waveform(if (active) level.coerceAtLeast(0.2f) else 0.35f, neon, Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 40.dp, vertical = 4.dp), bars = 31)
                // --- Cam sohbet karti ---
                val last = msgs.lastOrNull()
                val cardText = when {
                    err.isNotBlank() && !active -> err
                    vm.chatBusy && vm.streaming.isNotBlank() -> vm.streaming
                    vm.chatBusy -> "${chip.name} yazıyor…"
                    last != null && last.role == "sari" && vm.lastTypedAt > 0 && last.time >= vm.lastTypedAt && System.currentTimeMillis() - last.time < 180_000 -> last.text
                    active && lines.isNotEmpty() -> lines.last().let { (if (it.user) "Sen: " else "") + it.text }
                    last != null && last.role == "sari" && System.currentTimeMillis() - last.time < 20 * 60_000 -> last.text
                    else -> "Merhaba ${com.erhanyaman.sari.data.Personal.address(app, chip.id)},\nsenin için ne yapabilirim?"
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
                    .shadow(16.dp, RoundedCornerShape(28.dp), spotColor = neon, ambientColor = neon)
                    .background(Brush.verticalGradient(listOf(Color(0xE60A1628), Color(0xF0040A14))), RoundedCornerShape(28.dp))
                    .border(2.dp, Brush.horizontalGradient(listOf(neon.copy(alpha = 0.7f), neon, neon.copy(alpha = 0.7f))), RoundedCornerShape(28.dp))
                    .clip(RoundedCornerShape(28.dp)).clickable { nav.go("chat") }.padding(horizontal = 14.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Waveform(if (speaking) level.coerceAtLeast(0.3f) else 0.4f, neon, Modifier.size(44.dp, 34.dp), bars = 7)
                    Box(Modifier.padding(horizontal = 10.dp).width(1.dp).height(46.dp).background(Color(0x55FFFFFF)))
                    Text(cardText, color = if (err.isNotBlank() && !active) Color(0xFFFF9A8A) else Color.White, fontSize = 18.sp, lineHeight = 24.sp,
                        modifier = Modifier.weight(1f).heightIn(max = 120.dp).verticalScroll(rememberScrollState()))
                    Box(Modifier.size(42.dp).border(1.2.dp, neon.copy(alpha = 0.6f), CircleShape).clip(CircleShape)
                        .clickable { clip.setText(androidx.compose.ui.text.AnnotatedString(cardText)) }, contentAlignment = Alignment.Center) {
                        Icon(Icons.Outlined.ContentCopy, "Kopyala", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
                // --- Hizli karakter seridi ---
                androidx.compose.animation.AnimatedVisibility(quickSwitch) {
                    val all by app.chips.chips.collectAsState()
                    androidx.compose.foundation.lazy.LazyRow(Modifier.fillMaxWidth().padding(horizontal = 12.dp).background(Color(0xE6040A14), RoundedCornerShape(24.dp))
                        .border(1.dp, neon.copy(alpha = 0.6f), RoundedCornerShape(24.dp)).padding(vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 8.dp)) {
                        items(all.size) { i ->
                            val c = all[i]
                            val sel = c.id == chip.id
                            Column(Modifier.width(56.dp).clip(RoundedCornerShape(12.dp)).clickable { quickSwitch = false; vm.selectCharacter(c) }, horizontalAlignment = Alignment.CenterHorizontally) {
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
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(64.dp)
                    .background(Color(0xE6040A14), RoundedCornerShape(32.dp)).border(1.6.dp, Brush.horizontalGradient(listOf(neon.copy(alpha = 0.5f), neon, neon.copy(alpha = 0.5f))), RoundedCornerShape(32.dp))
                    .padding(start = 8.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).border(1.6.dp, ring, CircleShape).clip(CircleShape).clickable { quickSwitch = !quickSwitch }, contentAlignment = Alignment.Center) {
                        Portrait(chip, Modifier.fillMaxSize())
                    }
                    Box(Modifier.padding(horizontal = 10.dp).width(1.dp).fillMaxHeight(0.55f).background(Color(0x55FFFFFF)))
                    Box(Modifier.weight(1f)) {
                        if (input.isEmpty()) Text("Mesajını yaz...", color = Color(0xFF94A3B8), fontSize = 17.sp)
                        BasicTextField(input, { input = it }, singleLine = true, textStyle = TextStyle(color = Color.White, fontSize = 17.sp), cursorBrush = SolidColor(neon),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send), keyboardActions = KeyboardActions(onSend = { send() }), modifier = Modifier.fillMaxWidth())
                    }
                    SmallIcon(Icons.Outlined.Image, "Fotoğraf") { gallery.launch("image/*") }
                    SmallIcon(Icons.Outlined.PhotoCamera, "Kamera") { camera.launch(photoUri) }
                    if (com.erhanyaman.sari.util.FeatureFlags.FILE_TOOLS) SmallIcon(Icons.Outlined.Description, "Dosya") { filePick.launch("*/*") }
                    Box(Modifier.size(50.dp).background(Color(0xFF0B1A2E), CircleShape).border(1.dp, neon.copy(alpha = 0.5f), CircleShape).clip(CircleShape).clickable { send() }, contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Gönder", tint = neon, modifier = Modifier.size(26.dp))
                    }
                }
                // --- Kontrol cubugu: Mikrofon | dinleme halkasi | Ses ---
                Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).height(112.dp), contentAlignment = Alignment.Center) {
                    Row(Modifier.fillMaxWidth().height(96.dp).align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color(0xE60A1628), Color(0xF0040A14))), RoundedCornerShape(44.dp))
                        .border(1.6.dp, neon.copy(alpha = 0.7f), RoundedCornerShape(44.dp)).padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        ToggleControl(if (micOn) Icons.Filled.Mic else Icons.Filled.MicOff, "Mikrofon", micOn) { app.voice.setMic(!micOn) }
                        Spacer(Modifier.weight(1f))
                        ToggleControl(if (soundOn) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff, "Ses", soundOn) { app.voice.setSound(!soundOn) }
                    }
                    Box(Modifier.size(108.dp).align(Alignment.TopCenter).shadow(26.dp, CircleShape, spotColor = neon, ambientColor = neon)
                        .background(Brush.radialGradient(listOf(Color(0xFF0B1A2E), Color(0xFF02060C))), CircleShape)
                        .border(3.dp, neon, CircleShape).padding(7.dp).border(1.dp, neon.copy(alpha = 0.5f), CircleShape).clip(CircleShape)
                        .combinedClickable(onClick = {
                            when {
                                !app.voice.active -> activity.startVoice()
                                speaking -> app.voice.stopSpeaking()
                                else -> app.voice.stop()
                            }
                        }, onLongClick = { app.voice.stop() }), contentAlignment = Alignment.Center) {
                        if (speaking) Icon(Icons.Filled.Stop, "Konuşmayı durdur", tint = neon, modifier = Modifier.size(40.dp))
                        else Waveform(if (active) level.coerceAtLeast(0.3f) else 0.35f, neon, Modifier.size(56.dp, 44.dp), bars = 5)
                    }
                }
                Row(Modifier.padding(bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Waveform(0.5f, neon, Modifier.size(30.dp, 18.dp), bars = 7)
                    Text(when { !active -> "Dinleme kapalı · başlatmak için dokun"; speaking -> "Konuşuyor · susturmak için dokun"; state == LiveState.CONNECTING -> "Bağlanıyor…"; else -> "Dinliyorum... konuşman yeterli" },
                        color = Color(0xFFE2E8F0), fontSize = 13.sp, modifier = Modifier.padding(horizontal = 10.dp))
                    Waveform(0.5f, neon, Modifier.size(30.dp, 18.dp), bars = 7)
                }
            }
            if (chip.id == "deli" && app.settings.deliScreenFx) DeliOverlay(vm, Modifier.fillMaxSize())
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
    val neon = Color(Themes.byId(vm.app.settings.themeId).accent)
    ModalDrawerSheet(drawerContainerColor = Color.Transparent, modifier = Modifier.width(320.dp)) {
        Column(Modifier.fillMaxHeight().background(Brush.verticalGradient(listOf(Color(0xFF081424), Color(0xFF040A14))), RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
            .border(1.5.dp, Brush.verticalGradient(listOf(neon, neon.copy(alpha = 0.3f))), RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp))
            .verticalScroll(rememberScrollState()).statusBarsPadding().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                Portrait(chip, Modifier.size(74.dp).shadow(16.dp, CircleShape, spotColor = Color(chip.color)).border(2.5.dp, Color(chip.color), CircleShape))
                Spacer(Modifier.width(12.dp))
                Column {
                    Crown(Color(0xFFFBBF24), Modifier.padding(start = 70.dp).size(30.dp, 18.dp))
                    BrandTitle(28.sp, neon)
                    Text("✦ ${chip.name} · ${chip.title}", color = neon, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Canvas(Modifier.fillMaxWidth().height(14.dp).padding(bottom = 6.dp)) {
                val p = androidx.compose.ui.graphics.Path(); p.moveTo(size.width * 0.3f, size.height * 0.8f)
                p.cubicTo(size.width * 0.55f, 0f, size.width * 0.75f, size.height, size.width, size.height * 0.2f)
                drawPath(p, Brush.horizontalGradient(listOf(Color.Transparent, neon, Color.Transparent)), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f))
            }
            val items = listOf(
                Triple(Icons.Outlined.Home, "Ana Sayfa", ""), Triple(Icons.Outlined.ChatBubbleOutline, "Sohbet", "chat"),
                Triple(Icons.Outlined.Mic, "Ses Profilleri", "profiles"), Triple(Icons.Outlined.Groups, "Uzmanlar", "experts"),
                Triple(Icons.Outlined.FitnessCenter, "Spor & Diyet", "sport"), Triple(Icons.Outlined.MonitorHeart, "Sağlık", "health"),
                Triple(Icons.Outlined.School, "Eğitim", "edu"), Triple(Icons.Outlined.SportsEsports, "Eğlence", "fun"),
                Triple(Icons.Outlined.Search, "Mesajlar ve Aramalar", "page:phonelog"), Triple(Icons.Outlined.Insights, "İlerleme Takibi", "page:progress"),
                Triple(Icons.Outlined.Handyman, "Araçlar", "tools"), Triple(Icons.Outlined.Radio, "ERO FM Radyo", "page:radio"), Triple(Icons.Outlined.SportsSoccer, "Maç Sonuçları", "page:matches"), Triple(Icons.Outlined.WorkspacePremium, "Premium Satın Al", "page:store"),
                Triple(Icons.Outlined.CardGiftcard, "Promosyon Kodu", "page:promo"), Triple(Icons.Outlined.BookmarkBorder, "Hatırlatıcı", "page:auto"),
                Triple(Icons.Outlined.PhoneAndroid, "Telefon Kontrolü ve Otomasyon", "page:phone"), Triple(Icons.Outlined.Memory, "Yapay Zeka Bağlantıları", "connections"),
                Triple(Icons.Outlined.Palette, "Tema & Profil", "theme"), Triple(Icons.Outlined.Settings, "Ayarlar", "settings"),
            )
            items.forEachIndexed { i, (icon, label, route) ->
                val first = i == 0
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)
                    .then(if (first) Modifier.shadow(12.dp, RoundedCornerShape(14.dp), spotColor = neon, ambientColor = neon) else Modifier)
                    .background(if (first) Color(0xFF0C2340) else Color(0xFF0A1626), RoundedCornerShape(14.dp))
                    .border(if (first) 1.8.dp else 1.dp, if (first) neon else neon.copy(alpha = 0.18f), RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp)).clickable { close(); if (route.isNotBlank()) nav.go(route) }.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).background(Color(0xFF0D2236), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                        Icon(icon, null, tint = neon, modifier = Modifier.size(26.dp))
                    }
                    Spacer(Modifier.width(14.dp))
                    Text(label, color = Color.White, fontSize = 17.sp, modifier = Modifier.weight(1f), lineHeight = 20.sp)
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Color.White, modifier = Modifier.size(26.dp))
                }
            }
        }
    }
}

/** "EROAİ" yazisi: ERO gumus, Aİ tema renginde. */
@Composable
fun BrandTitle(size: androidx.compose.ui.unit.TextUnit, neon: Color, modifier: Modifier = Modifier) {
    Row(modifier) {
        Text("ERO", fontSize = size, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            style = TextStyle(brush = Brush.verticalGradient(listOf(Color.White, Color(0xFFE2E8F0), Color(0xFF94A3B8)))))
        Text("Aİ", fontSize = size, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
            style = TextStyle(brush = Brush.verticalGradient(listOf(neon.copy(alpha = 0.8f), neon, Color(0xFF1D4ED8)))))
    }
}

@Composable
private fun GlassCircle(icon: ImageVector, desc: String, count: Int, neon: Color, onClick: () -> Unit) {
    Box {
        Box(Modifier.size(46.dp).background(Color(0x99040A14), CircleShape).border(1.4.dp, Color.White.copy(alpha = 0.55f), CircleShape).clip(CircleShape).clickable(onClick = onClick),
            contentAlignment = Alignment.Center) { Icon(icon, desc, tint = Color.White, modifier = Modifier.size(24.dp)) }
        if (count > 0) Box(Modifier.align(Alignment.TopEnd).offset(x = 1.dp, y = 1.dp).size(13.dp).background(neon, CircleShape).border(1.5.dp, Color.Black, CircleShape))
    }
}

/** Karakterin etrafinda donen HUD halkasi: olcek cizgileri ve renkli yaylar. */
@Composable
private fun HudRing(spin: Float, neon: Color, level: Float, modifier: Modifier) {
    Canvas(modifier) {
        val c = center; val r = size.minDimension / 2f
        drawCircle(Brush.radialGradient(listOf(neon.copy(alpha = 0.10f + level * 0.15f), Color.Transparent), c, r), r, c)
        val ticks = 72
        for (i in 0 until ticks) {
            val a = Math.toRadians((i * 360.0 / ticks) + spin * 0.3)
            val r1 = r * 0.86f; val r2 = r * (if (i % 6 == 0) 0.81f else 0.84f)
            drawLine(neon.copy(alpha = 0.45f), Offset(c.x + r1 * kotlin.math.cos(a).toFloat(), c.y + r1 * kotlin.math.sin(a).toFloat()),
                Offset(c.x + r2 * kotlin.math.cos(a).toFloat(), c.y + r2 * kotlin.math.sin(a).toFloat()), strokeWidth = 2f)
        }
        val tl = androidx.compose.ui.geometry.Offset(c.x - r * 0.95f, c.y - r * 0.95f); val sz = androidx.compose.ui.geometry.Size(r * 1.9f, r * 1.9f)
        drawArc(Color(0xFF22D3EE), 150f + spin, 60f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(9f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawArc(Color(0xFF14B8A6).copy(alpha = 0.7f), 215f + spin, 70f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(3f))
        drawArc(Color(0xFFFACC15), 300f + spin, 55f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(9f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawArc(Color(0xFFA855F7), 20f + spin, 55f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(9f, cap = androidx.compose.ui.graphics.StrokeCap.Round))
        drawCircle(neon.copy(alpha = 0.25f), r * 0.78f, c, style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f))
    }
}
