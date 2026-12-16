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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.animateFloat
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
        val navReq by app.tools.navRequest.collectAsState()
        LaunchedEffect(navReq) { navReq?.let { r -> if (r == "home") nav.home() else nav.go(r); app.tools.navRequest.value = null } }
        Box(Modifier.fillMaxSize().background(Color(0xFF050304))) {
            AnimatedContent(nav.current, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "nav") { route ->
                Route(route, vm, nav, activity)
            }
            TransformOverlay(vm)
            SeasonOverlay(app.settings.highQuality)
        }
        ConfirmDialog(vm)
        CharacterFormDialog(vm)
        PremiumDialog(vm, nav)
    }
}

@Composable
private fun Route(r: String, vm: MainViewModel, nav: Nav, activity: MainActivity) {
    when {
        r == "splash" -> Splash(vm) { nav.replace(if (vm.app.settings.onboardingDone) "home" else "onboarding") }
        r == "onboarding" -> OnboardingScreen(vm) { nav.replace("home"); if (vm.app.settings.onboardingDone) nav.go("page:wizard") }
        r == "home" -> HomeScreenV2(vm, nav, activity)
        r == "chat" -> ChatScreen(vm, nav)
        r == "profiles" -> ProfilesScreen(vm, nav)
        r == "experts" -> ExpertsScreen(vm, nav)
        r == "connections" -> ConnectionsScreen(vm, nav)
        r == "settings" -> SettingsMenu(vm, nav)
        r == "sport" -> SportScreen(vm, nav)
        r == "health" -> HealthScreen(vm, nav)
        r == "edu" -> EducationScreen(vm, nav)
        r == "fun" -> FunScreen(vm, nav)
        r == "tools" -> ToolsHub(vm, nav)
        r == "theme" -> ThemeStudio(vm, nav)
        r.startsWith("tool:") -> ToolPage(r.removePrefix("tool:"), vm, nav)
        r.startsWith("page:") -> GenericPage(r.removePrefix("page:"), vm, nav, activity)
        else -> HomeScreenV2(vm, nav, activity)
    }
}

@Composable
private fun Splash(vm: MainViewModel, onDone: () -> Unit) {
    val app = vm.app
    val t = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) {
        app.sfx.intro()
        t.animateTo(1f, androidx.compose.animation.core.tween(2600, easing = androidx.compose.animation.core.LinearEasing))
        delay(150); onDone()
        // Acilista ERHAN kendini tanitir (ses acik ve anahtar varsa)
        if (app.settings.autoListen) app.voice.welcomeOnConnect = app.settings.startupGreeting
        else if (app.settings.startupGreeting) { delay(500); app.voice.welcome() }
    }
    val v = t.value
    fun seg(a: Float, b: Float) = ((v - a) / (b - a)).coerceIn(0f, 1f)
    val appear = seg(0f, 0.35f); val flare = seg(0.30f, 0.55f); val text = seg(0.5f, 0.75f)
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "sp")
    val spin by inf.animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(4000, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val c = center; val r = size.minDimension * 0.42f
            // isik patlamasi
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFF1E6BFF).copy(alpha = 0.55f * appear), Color(0xFF22D3EE).copy(alpha = 0.18f * appear), Color.Transparent), c, r * (0.6f + 0.9f * appear)), r * 1.6f, c)
            // donen enerji halkalari
            for (k in 0 until 3) {
                val rr = r * (0.95f + 0.08f * k)
                drawArc(listOf(Color(0xFF38BDF8), Color(0xFFFBBF24), Color(0xFF22D3EE))[k].copy(alpha = 0.8f * appear), spin * (if (k % 2 == 0) 1f else -1f) + k * 40f, 70f + 50f * appear, false,
                    androidx.compose.ui.geometry.Offset(c.x - rr, c.y - rr), androidx.compose.ui.geometry.Size(rr * 2, rr * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(6f - k))
            }
            // gozlerin parlamasi
            val f = kotlin.math.sin(flare * Math.PI.toFloat())
            if (f > 0f) for (ex in listOf(-0.19f, 0.19f)) {
                val p = androidx.compose.ui.geometry.Offset(c.x + r * ex * 1.45f, c.y - r * 0.26f)
                drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White.copy(alpha = f), Color(0xFF38BDF8).copy(alpha = 0.7f * f), Color.Transparent), p, r * 0.35f), r * 0.35f, p)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.erhanyaman.sari.R.drawable.erhan_logo), "EROAİ",
                Modifier.fillMaxWidth(0.72f).aspectRatio(1f).graphicsLayer {
                    alpha = appear; val sc = 0.6f + 0.4f * appear; scaleX = sc; scaleY = sc; rotationZ = (1f - appear) * -12f
                })
            Spacer(Modifier.height(18.dp))
            Text("Kişisel Yapay Zeka Asistanın", color = Color.White.copy(alpha = text), fontSize = 18.sp)
            Spacer(Modifier.height(16.dp))
            Waveform(0.4f + 0.5f * text, Gold, Modifier.fillMaxWidth(0.7f).height(46.dp))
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
        title = { Text("${chip.name} · " + when { chip.locked -> "Kilitli"; chip.exclusive -> "Özel"; else -> "Premium" }, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Portrait(chip, Modifier.size(110.dp).border(2.dp, Color(chip.color), CircleShape))
                Text(chip.title, color = Color(chip.color), fontWeight = FontWeight.Bold)
                Text(chip.expertise.substringBefore(". ") + ".", color = Color(0xFFDAD2D6), fontSize = 14.sp)
                Text(if (chip.locked) "${chip.name} şu an kilitli; çok yakında açılacak. Takipte kal!"
                    else if (chip.exclusive) "${chip.name} kilitli bir karakterdir; Premium üyelik açmaz. Yalnızca yöneticinin sana özel verdiği kodla açılır (Menü > Promosyon Kodu)."
                    else "Uzman karakterler EROAİ Premium veya karakter kartı ile kullanılır. Ücretsiz karakterler: ERHAN, LİNA, DEDE.", color = TextDim, fontSize = 13.sp)
            }
        },
        confirmButton = {
            if (chip.locked) TextButton(onClick = { app.tools.premiumPrompt.value = null }) { Text("Tamam", color = Gold) } else
            Button(onClick = { app.tools.premiumPrompt.value = null; nav.go(if (chip.exclusive) "page:promo" else "page:license") }, colors = ButtonDefaults.buttonColors(containerColor = RealGold, contentColor = Color.Black)) {
                Text(if (chip.exclusive) "Kod gir" else "Premium'a geç")
            }
        },
        dismissButton = {
            TextButton(onClick = { app.tools.premiumPrompt.value = null; app.voice.startIntro(chip) }) { Text("Tanıtımı dinle", color = Gold) }
        },
    )
}
