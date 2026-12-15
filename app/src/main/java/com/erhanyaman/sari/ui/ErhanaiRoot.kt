package com.erhanyaman.sari.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.live.LiveState
import com.erhanyaman.sari.update.Updater
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream

@Composable
fun ErhanaiRoot(activity: MainActivity) {
    val vm: MainViewModel = viewModel()
    SariTheme(mode = "dark") {
        var settingsOpen by rememberSaveable { mutableStateOf(false) }
        var chipsOpen by rememberSaveable { mutableStateOf(false) }
        var inboxOpen by rememberSaveable { mutableStateOf(false) }
        var infoOpen by rememberSaveable { mutableStateOf(false) }
        Box(Modifier.fillMaxSize().background(Black)) {
            MainScreen(vm, activity, onSettings = { settingsOpen = true }, onChips = { chipsOpen = true }, onInbox = { inboxOpen = true }, onInfo = { infoOpen = true })
            AnimatedVisibility(settingsOpen, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                SettingsSheet(vm, activity, onClose = { settingsOpen = false })
            }
            AnimatedVisibility(inboxOpen, enter = slideInVertically { it }, exit = slideOutVertically { it }) {
                SubPageScaffold("Mesaj kutusu", onBack = { inboxOpen = false }) { InboxPage(vm) }
            }
        }
        if (chipsOpen) ChipsSheet(vm, onDismiss = { chipsOpen = false })
        if (infoOpen) InfoDialog(vm, onDismiss = { infoOpen = false })
        ConfirmDialog(vm)
    }
}

@Composable
private fun MainScreen(vm: MainViewModel, activity: MainActivity, onSettings: () -> Unit, onChips: () -> Unit, onInbox: () -> Unit, onInfo: () -> Unit) {
    val app = vm.app
    val state by app.voice.state.collectAsState()
    val level by app.voice.level.collectAsState()
    val lines by app.voice.lines.collectAsState()
    val error by app.voice.error.collectAsState()
    val chip by app.chips.active.collectAsState()
    val tick by app.settings.changes.collectAsState()
    val update by app.updater.state.collectAsState()
    val hq = remember(tick) { app.settings.highQuality }
    var input by rememberSaveable { mutableStateOf("") }
    val ctx = LocalContext.current

    LaunchedEffect(Unit) {
        if (app.settings.autoUpdateCheck) app.updater.check()
    }

    fun sendBitmap(b: Bitmap?) {
        if (b == null) return
        val scale = 768f / maxOf(b.width, b.height)
        val s = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt(), (b.height * scale).toInt(), true) else b
        val bos = ByteArrayOutputStream(); s.compress(Bitmap.CompressFormat.JPEG, 82, bos)
        app.voice.sendImage(bos.toByteArray(), "Bu görüntüye bak ve kısaca ne gördüğünü anlat.")
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { sendBitmap(it) }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let { u -> sendBitmap(runCatching { ctx.contentResolver.openInputStream(u)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()) }
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        // Ust cubuk
        Row(Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clickable { onChips() }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(chip.name, color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Medium, letterSpacing = 9.sp)
                Icon(Icons.Filled.KeyboardArrowDown, "Çip seç", tint = Gold, modifier = Modifier.padding(start = 6.dp).size(26.dp))
            }
            Spacer(Modifier.weight(1f))
            Icon(Icons.Outlined.Info, "Bilgi", tint = Color(0xFFD6D2CA), modifier = Modifier.size(30.dp).clickable { onInfo() })
            Spacer(Modifier.width(22.dp))
            val dot = when (state) {
                LiveState.LISTENING, LiveState.SPEAKING, LiveState.THINKING -> Color(0xFF39D353)
                LiveState.CONNECTING -> Gold
                LiveState.ERROR -> Color(0xFFE5484D)
                LiveState.OFF -> Color(0xFF5B5853)
            }
            Box(Modifier.size(10.dp).background(dot, CircleShape))
            Spacer(Modifier.width(22.dp))
            Icon(Icons.Outlined.Settings, "Ayarlar", tint = Color(0xFFD6D2CA), modifier = Modifier.size(32.dp).clickable { onSettings() })
        }
        Row(Modifier.fillMaxWidth().padding(end = 16.dp, top = 12.dp), horizontalArrangement = Arrangement.End) {
            Box {
                Icon(Icons.Outlined.MailOutline, "Mesaj kutusu", tint = Color(0xFFD6D2CA), modifier = Modifier.size(32.dp).clickable { onInbox() })
                if (update is Updater.State.Available) Box(Modifier.size(9.dp).background(Gold, CircleShape).align(Alignment.TopEnd))
            }
        }

        // Halka
        Box(Modifier.fillMaxWidth().aspectRatio(1.05f).clickable(indication = null, interactionSource = null) { activity.toggleVoice() }, contentAlignment = Alignment.Center) {
            Orb(state, level, Color(chip.color), hq, Modifier.fillMaxSize())
        }

        Text(state.label, color = Gold, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 6.sp, fontSize = 15.sp,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)

        // Konusma metni (eskiler yukari dogru soner)
        Box(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp)
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .drawWithContent {
                    drawContent()
                    drawRect(Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black), blendMode = BlendMode.DstIn)
                },
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val show = lines.takeLast(6)
                show.forEachIndexed { i, l ->
                    val age = show.size - 1 - i
                    val alpha = (1f - age * 0.22f).coerceAtLeast(0.25f)
                    Text(
                        l.text, textAlign = TextAlign.Center,
                        color = (if (l.user) TextDim else Color(0xFFF2EEE6)).copy(alpha = alpha),
                        fontSize = if (l.user) 17.sp else 20.sp, lineHeight = if (l.user) 22.sp else 27.sp,
                    )
                }
                if (error.isNotBlank()) Text(error, color = Color(0xFFFF8A80), fontSize = 14.sp, textAlign = TextAlign.Center)
                if (lines.isEmpty() && error.isBlank() && state == LiveState.OFF) {
                    Text("Konuşmak için mikrofona dokun. Sonra sadece konuş; ${chip.name} seni dinler ve sen sustuğunda cevap verir.",
                        color = TextDim, textAlign = TextAlign.Center, fontSize = 16.sp)
                }
            }
        }

        // Alt cubuk
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).height(66.dp).background(Color(0xFF110E0A), RoundedCornerShape(33.dp))
                    .border(1.5.dp, Color(0xFF4E3B18), RoundedCornerShape(33.dp)).padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.PhotoLibrary, "Galeri", tint = Gold, modifier = Modifier.size(30.dp).clickable { gallery.launch("image/*") })
                Spacer(Modifier.width(14.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (input.isEmpty()) Text("YAZ...", color = Color(0xFF8C8679), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    BasicTextField(
                        input, { input = it }, singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
                        cursorBrush = SolidColor(Gold),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { app.voice.sendText(input); input = "" }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (input.isNotBlank()) Icon(Icons.AutoMirrored.Filled.Send, "Gönder", tint = Gold, modifier = Modifier.size(26.dp).clickable { app.voice.sendText(input); input = "" })
            }
            Spacer(Modifier.width(12.dp))
            Box(
                Modifier.size(66.dp).background(Color(0xFF14110D), CircleShape).border(1.5.dp, Color(0xFF3A342B), CircleShape).clickable { camera.launch(null) },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Outlined.PhotoCamera, "Kamera", tint = Color(0xFFD6D2CA), modifier = Modifier.size(32.dp)) }
            Spacer(Modifier.width(12.dp))
            val on = app.voice.active || state != LiveState.OFF && state != LiveState.ERROR
            Box(
                Modifier.size(76.dp).background(if (on) Gold else Color(0xFF14110D), CircleShape)
                    .border(if (on) 0.dp else 1.5.dp, Gold, CircleShape)
                    .clickable { app.sfx.tick(); activity.toggleVoice() },
                contentAlignment = Alignment.Center,
            ) { Icon(if (on) Icons.Filled.Mic else Icons.Filled.MicOff, "Mikrofon", tint = if (on) Color(0xFF1A1206) else Gold, modifier = Modifier.size(36.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChipsSheet(vm: MainViewModel, onDismiss: () -> Unit) {
    val app = vm.app
    val chips by app.chips.chips.collectAsState()
    val active by app.chips.active.collectAsState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFF0E0C0A), dragHandle = { Box(Modifier.padding(top = 12.dp).size(50.dp, 6.dp).background(Color(0xFF55524D), CircleShape)) }) {
        Column(Modifier.fillMaxWidth().padding(bottom = 40.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("AI MODELLERİ", color = Color(0xFFD6D2CA), fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, letterSpacing = 7.sp, fontSize = 17.sp,
                modifier = Modifier.padding(vertical = 18.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 18.dp, vertical = 16.dp)) {
                items(chips, key = { it.id }) { c ->
                    ChipCard(c, c.id == active.id) {
                        if (c.id != active.id) {
                            app.chips.select(c.id)
                            app.sfx.tick()
                            app.voice.restartForChip()
                        }
                    }
                }
            }
            Text("Takmak istediğin çipe dokun. Konuşma yeni modelin sesiyle sürer.", color = Color(0xFFCFCBC3), textAlign = TextAlign.Center,
                fontSize = 17.sp, modifier = Modifier.padding(horizontal = 30.dp, vertical = 12.dp))
        }
    }
}

@Composable
private fun InfoDialog(vm: MainViewModel, onDismiss: () -> Unit) {
    val app = vm.app
    val state by app.voice.state.collectAsState()
    val error by app.voice.error.collectAsState()
    val chip by app.chips.active.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${chip.name} nasıl kullanılır?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Mikrofona bir kez dokun, sonra sadece konuş. Sustuğunda ${chip.name} cevap verir; o konuşurken kulaklıkla araya girebilirsin.")
                Text("Örnekler: \"YouTube'u aç\", \"Pilim ne durumda?\", \"Grup 1'e yarın 8'de toplantı var yaz\", \"Bugün İstanbul'da hava nasıl?\", \"10 dakika sonra ilacımı hatırlat\".")
                Text("Durum: ${state.label}" + if (error.isNotBlank()) "\n$error" else "", color = TextDim)
                Text("Ses: ${chip.voice} · Model: ${app.settings.liveModel}", color = TextDim, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Tamam", color = Gold) } },
        containerColor = CardFill,
    )
}

@Composable
private fun ConfirmDialog(vm: MainViewModel) {
    val app = vm.app
    val p by app.tools.pending.collectAsState()
    val action = p ?: return
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = {},
        title = { Text(action.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Seviye 2 – Onaylı işlem", color = Gold, fontSize = 13.sp)
                action.details.forEach { (k, v) ->
                    Text(k, color = TextDim, fontSize = 12.sp)
                    Text(v, fontSize = 16.sp)
                }
                Text("Sesli \"evet\" de ya da Onayla'ya bas.", color = TextDim, fontSize = 12.sp)
            }
        },
        confirmButton = {
            Button(onClick = { scope.launch { app.tools.confirmFromUi()?.let { app.voice.reportToAssistant(it) } } }) { Text("Onayla") }
        },
        dismissButton = { TextButton(onClick = { app.tools.cancelFromUi(); app.voice.reportToAssistant("Kullanıcı işlemi iptal etti.") }) { Text("İptal", color = Gold) } },
        containerColor = CardFill,
    )
}

@Composable
fun SubPageScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    BackHandler { onBack() }
    Column(Modifier.fillMaxSize().background(Black).statusBarsPadding().navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
            Box(Modifier.size(56.dp).background(Color(0xFF1A1816), CircleShape).border(1.dp, Color(0xFF2E2B27), CircleShape).clickable { onBack() }.align(Alignment.CenterStart),
                contentAlignment = Alignment.Center) {
                Icon(androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack, "Geri", tint = Color.White)
            }
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Center))
        }
        Column(
            Modifier.fillMaxSize().imePadding().verticalScrollSafe().padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) { content(); Spacer(Modifier.height(30.dp)) }
    }
}

@Composable
fun Modifier.verticalScrollSafe(): Modifier = this.then(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()))
