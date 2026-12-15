package com.erhanyaman.sari.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Handyman
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.live.LiveState
import com.erhanyaman.sari.update.Updater
import kotlinx.coroutines.delay
import java.io.ByteArrayOutputStream

/** Basit yigin tabanli gezinme. */
class Nav(private val stack: MutableList<String>) {
    val current: String get() = stack.last()
    val canBack: Boolean get() = stack.size > 1
    fun go(r: String) { if (stack.last() != r) stack.add(r) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    fun replace(r: String) { stack[stack.lastIndex] = r }
    fun home() { while (stack.size > 1) stack.removeAt(stack.lastIndex); stack[0] = "home" }
}

@Composable
fun ErhanAiApp(activity: MainActivity) {
    val vm: MainViewModel = viewModel()
    val app = vm.app
    val tick by app.settings.changes.collectAsState()
    LaunchedEffect(tick) { AccentState.color = Color(app.settings.accent) }
    SariTheme(mode = "dark") {
        val stack = remember { mutableStateListOf("splash") }
        val nav = remember { Nav(stack) }
        BackHandler(enabled = nav.canBack) { nav.back() }
        Box(Modifier.fillMaxSize().background(Color(0xFF050304))) {
            AnimatedContent(nav.current, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "nav") { route ->
                Route(route, vm, nav, activity)
            }
            TransformOverlay(vm)
        }
        ConfirmDialog(vm)
        PremiumDialog(vm, nav)
    }
}

@Composable
private fun Route(r: String, vm: MainViewModel, nav: Nav, activity: MainActivity) {
    when {
        r == "splash" -> Splash(vm) { nav.replace("home") }
        r == "home" -> Home(vm, nav, activity)
        r == "chat" -> ChatScreen(vm, nav)
        r == "profiles" -> ProfilesScreen(vm, nav)
        r == "experts" -> ExpertsScreen(vm, nav)
        r == "connections" -> ConnectionsScreen(vm, nav)
        r == "settings" -> SettingsMenu(vm, nav)
        r == "sport" -> SportScreen(vm, nav)
        r == "health" -> HealthScreen(vm, nav)
        r == "edu" -> EducationScreen(vm, nav)
        r == "fun" -> FunScreen(vm, nav)
        r == "tools" -> ToolsScreen(vm, nav)
        r == "theme" -> ThemeProfileScreen(vm, nav)
        r.startsWith("tool:") -> ToolPage(r.removePrefix("tool:"), vm, nav)
        r.startsWith("page:") -> GenericPage(r.removePrefix("page:"), vm, nav, activity)
        else -> Home(vm, nav, activity)
    }
}

@Composable
private fun Splash(vm: MainViewModel, onDone: () -> Unit) {
    var p by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (p < 1f) { delay(18); p = (p + 0.025f).coerceAtMost(1f) }
        delay(250); onDone()
    }
    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(30.dp))
            Box(Modifier.fillMaxWidth(0.82f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                val ch by vm.app.chips.active.collectAsState()
                Portrait(ch, Modifier.fillMaxSize().shadow(40.dp, CircleShape, spotColor = Gold, ambientColor = Gold).border(3.dp, Gold, CircleShape))
            }
            Spacer(Modifier.height(10.dp))
            Crown(Gold, Modifier.size(90.dp, 56.dp))
            Logo(46.sp)
            Text("Kişisel Yapay Zeka Asistanın", color = Color.White, fontSize = 18.sp)
            Spacer(Modifier.height(24.dp))
            Waveform(0.7f, Gold, Modifier.fillMaxWidth().height(60.dp))
            Spacer(Modifier.weight(1f))
            Text("Başlatılıyor...", color = Color.White, fontSize = 16.sp)
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator({ p }, Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)), color = Gold, trackColor = Color(0xFF2A1218))
                Text("%${(p * 100).toInt()}", color = Color.White, modifier = Modifier.padding(start = 10.dp))
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun Home(vm: MainViewModel, nav: Nav, activity: MainActivity) {
    val app = vm.app
    val chip by app.chips.active.collectAsState()
    val state by app.voice.state.collectAsState()
    val level by app.voice.level.collectAsState()
    val lines by app.voice.lines.collectAsState()
    val err by app.voice.error.collectAsState()
    val update by app.updater.state.collectAsState()
    LaunchedEffect(Unit) { if (app.settings.autoUpdateCheck) app.updater.check() }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b -> b?.let { app.voice.sendImage(jpeg(it), "Bu görüntüye bak ve kısaca ne gördüğünü anlat.") } }
    val ring = Color(chip.color)
    val on = state != LiveState.OFF && state != LiveState.ERROR

    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).border(1.5.dp, Gold, CircleShape).clip(CircleShape).clickable { nav.go("settings") }, contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Menu, "Menü", tint = Color.White)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Crown(Gold, Modifier.size(40.dp, 24.dp))
                    Logo(30.sp)
                }
                Box(Modifier.size(42.dp).clip(CircleShape).clickable { nav.go("page:inbox") }, contentAlignment = Alignment.Center) {
                    Icon(if (update is Updater.State.Available) Icons.Outlined.NotificationsActive else Icons.Outlined.NotificationsNone, "Bildirimler", tint = RealGold, modifier = Modifier.size(28.dp))
                }
            }
            Text("Kişisel Yapay Zeka Asistanın", color = Color.White, fontSize = 15.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Karakter + neon halka
                Box(Modifier.fillMaxWidth(0.66f).aspectRatio(1f).padding(top = 8.dp).clickable { nav.go("profiles") }, contentAlignment = Alignment.Center) {
                    Orb(state, level, ring, app.settings.highQuality, Modifier.fillMaxSize())
                    Portrait(chip, Modifier.fillMaxSize(0.72f).border(2.dp, ring, CircleShape))
                }
                Text("${chip.name} · ${chip.title}", color = ring, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                // Karsilama balonu
                Row(Modifier.fillMaxWidth().neon(Gold, 30.dp).clip(RoundedCornerShape(30.dp)).clickable { activity.toggleVoice() }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(44.dp).border(1.5.dp, Gold, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (on) Icons.Filled.Mic else Icons.Filled.MicOff, null, tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    val last = lines.lastOrNull()
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                err.isNotBlank() && !on -> err
                                last != null -> last.text.take(160)
                                else -> "Merhaba ${app.settings.userName},\nSenin için ne yapabilirim?"
                            },
                            color = if (err.isNotBlank() && !on) Color(0xFFFF8A80) else Color.White, fontSize = 16.sp, maxLines = 4,
                        )
                        if (on) Text(state.label, color = Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                val grid = listOf(
                    Triple(Icons.Outlined.ChatBubbleOutline, "Sohbet", "chat"), Triple(Icons.Outlined.RecordVoiceOver, "Ses Profilleri", "profiles"),
                    Triple(Icons.Outlined.SupportAgent, "Uzmanlar", "experts"), Triple(Icons.Outlined.FitnessCenter, "Spor & Diyet", "sport"),
                    Triple(Icons.Outlined.Favorite, "Sağlık", "health"), Triple(Icons.Outlined.School, "Eğitim", "edu"),
                    Triple(Icons.Outlined.Celebration, "Eğlence", "fun"), Triple(Icons.Outlined.Handyman, "Araçlar", "tools"),
                    Triple(Icons.Outlined.Alarm, "Hatırlatıcı", "page:auto"), Triple(Icons.Outlined.Folder, "Dosyalar", "tool:file"),
                    Triple(Icons.Outlined.AutoMode, "Otomasyon", "page:phone"), Triple(Icons.Outlined.Settings, "Ayarlar", "settings"),
                )
                grid.chunked(4).forEach { row ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { (icon, label, route) -> GridButton(icon, label, Modifier.weight(1f)) { nav.go(route) } }
                    }
                }
                Spacer(Modifier.height(10.dp))
            }
            // Alt cubuk
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp).neon(Gold, 22.dp).padding(horizontal = 18.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Keyboard, "Yaz", tint = Color.White, modifier = Modifier.size(30.dp).clickable { nav.go("chat") })
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(66.dp).shadow(18.dp, CircleShape, spotColor = Gold, ambientColor = Gold).background(Color(0xFF14070B), CircleShape).border(2.5.dp, Gold, CircleShape)
                    .clip(CircleShape).clickable { app.sfx.tick(); activity.toggleVoice() }, contentAlignment = Alignment.Center) {
                    Icon(if (on) Icons.Filled.Mic else Icons.Filled.MicOff, "Mikrofon", tint = Gold, modifier = Modifier.size(34.dp))
                }
                Spacer(Modifier.weight(1f))
                Icon(Icons.Outlined.PhotoCamera, "Kamera", tint = Color.White, modifier = Modifier.size(30.dp).clickable { camera.launch(null) })
            }
        }
    }
}

fun jpeg(b: Bitmap, max: Int = 768): ByteArray {
    val scale = max.toFloat() / maxOf(b.width, b.height)
    val s = if (scale < 1f) Bitmap.createScaledBitmap(b, (b.width * scale).toInt(), (b.height * scale).toInt(), true) else b
    val bos = ByteArrayOutputStream(); s.compress(Bitmap.CompressFormat.JPEG, 85, bos)
    return bos.toByteArray()
}

@Composable
private fun PremiumDialog(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val c by app.tools.premiumPrompt.collectAsState()
    val chip = c ?: return
    AlertDialog(
        onDismissRequest = { app.tools.premiumPrompt.value = null },
        containerColor = CardFill,
        title = { Text("${chip.name} · Premium", color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Portrait(chip, Modifier.size(110.dp).border(2.dp, Color(chip.color), CircleShape))
                Text(chip.title, color = Color(chip.color), fontWeight = FontWeight.Bold)
                Text(chip.expertise.substringBefore(". ") + ".", color = Color(0xFFDAD2D6), fontSize = 14.sp)
                Text("Uzman karakterler ERHAN AI Premium (Pro veya Sınırsız seri anahtar) ile kullanılır. Ücretsiz karakterler: ERHAN, LİNA, DEDE.", color = TextDim, fontSize = 13.sp)
            }
        },
        confirmButton = {
            Button(onClick = { app.tools.premiumPrompt.value = null; nav.go("page:license") }, colors = ButtonDefaults.buttonColors(containerColor = RealGold, contentColor = Color.Black)) {
                Text("Premium'a geç")
            }
        },
        dismissButton = {
            TextButton(onClick = { app.tools.premiumPrompt.value = null; app.voice.startIntro(chip) }) { Text("Tanıtımı dinle", color = Gold) }
        },
    )
}
