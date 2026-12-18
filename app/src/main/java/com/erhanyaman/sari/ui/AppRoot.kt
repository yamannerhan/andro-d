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
            LevelUpOverlay()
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
        // Ozel gun (Noel, bayram, 23 Nisan...) ise kisa acilis muzigi; degilse standart acilis sesi
        if (com.erhanyaman.sari.data.Occasions.today(com.erhanyaman.sari.data.Occasions.parse(app.settings.storeConfig)) != null && app.settings.openingMusic)
            com.erhanyaman.sari.data.Occasions.playOnLaunch(app)
        else if (app.settings.openingMusic && com.erhanyaman.sari.data.Occasions.introSfxOn(app.settings.storeConfig)) app.sfx.intro()
        t.animateTo(1f, androidx.compose.animation.core.tween(3400, easing = androidx.compose.animation.core.FastOutSlowInEasing))
        delay(250); onDone()
        // Acilista ERHAN kendini tanitir (ses acik ve anahtar varsa)
        if (app.settings.autoListen) app.voice.welcomeOnConnect = app.settings.startupGreeting
        else if (app.settings.startupGreeting) { delay(500); app.voice.welcome() }
    }
    val v = t.value
    fun seg(a: Float, b: Float) = ((v - a) / (b - a)).coerceIn(0f, 1f)
    val warp = seg(0f, 0.35f); val orbit = seg(0.15f, 0.62f); val flash = seg(0.55f, 0.68f); val logo = seg(0.58f, 0.82f); val text = seg(0.72f, 0.95f)
    val inf = androidx.compose.animation.core.rememberInfiniteTransition(label = "sp")
    val spin by inf.animateFloat(0f, 360f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(5000, easing = androidx.compose.animation.core.LinearEasing)), label = "spin")
    val stars = remember { val r = kotlin.random.Random(7); List(140) { floatArrayOf(r.nextFloat() * 6.2832f, r.nextFloat(), r.nextFloat()) } }
    val cast = remember { com.erhanyaman.sari.live.ChipDefaults.ALL.filter { it.id in setOf("erhan", "lina", "dede", "falci", "doktor", "sporcu", "cocuk", "deli", "fm", "ogretmen") } }
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val minDim = minOf(maxWidth, maxHeight)
        androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
            val c = center; val maxR = size.maxDimension * 0.75f
            // 1) Isik hizi: yildizlar merkezden disari cizgi halinde akar
            stars.forEach { st ->
                val sp = 0.25f + st[2] * 0.75f
                val d0 = ((st[1] + warp * 1.6f * sp) % 1f)
                val len = (0.02f + 0.18f * warp * (1f - logo)) * sp
                val a = st[0]; val cx = kotlin.math.cos(a); val sy = kotlin.math.sin(a)
                val p1 = androidx.compose.ui.geometry.Offset(c.x + cx * d0 * maxR, c.y + sy * d0 * maxR)
                val p2 = androidx.compose.ui.geometry.Offset(c.x + cx * (d0 + len) * maxR, c.y + sy * (d0 + len) * maxR)
                drawLine(Color(0xFF7DD3FC).copy(alpha = (0.25f + 0.6f * st[2]) * (1f - 0.6f * logo)), p1, p2, strokeWidth = 1.5f + 2f * st[2])
            }
            // 2) Neon cekirdek ve donen halkalar
            val r = size.minDimension * 0.36f
            drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFF1E6BFF).copy(alpha = 0.5f * orbit), Color(0xFF22D3EE).copy(alpha = 0.15f * orbit), Color.Transparent), c, r * 1.4f), r * 1.4f, c)
            for (k in 0 until 4) {
                val rr = r * (0.9f + 0.09f * k) * (0.4f + 0.6f * orbit)
                drawArc(listOf(Color(0xFF38BDF8), Color(0xFFFBBF24), Color(0xFF22D3EE), Color(0xFFA855F7))[k].copy(alpha = 0.85f * orbit), spin * (if (k % 2 == 0) 1.2f else -0.9f) + k * 55f, 60f + 80f * orbit, false,
                    androidx.compose.ui.geometry.Offset(c.x - rr, c.y - rr), androidx.compose.ui.geometry.Size(rr * 2, rr * 2), style = androidx.compose.ui.graphics.drawscope.Stroke(7f - k, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
            // 3) Beyaz patlama
            val f = kotlin.math.sin(flash * Math.PI.toFloat())
            if (f > 0f) drawCircle(androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color.White.copy(alpha = 0.9f * f), Color(0xFF38BDF8).copy(alpha = 0.5f * f), Color.Transparent), c, maxR * (0.2f + 0.8f * flash)), maxR, c)
        }
        // Karakterler halka uzerinde donerek merkeze toplanir
        val orbitR = minDim * 0.40f * (1f - 0.85f * flash)
        cast.forEachIndexed { i, ch ->
            val ang = Math.toRadians((spin * 0.6f + i * 360f / cast.size).toDouble())
            val a = orbit * (1f - flash)
            if (a > 0.01f) Portrait(ch, Modifier.size(minDim * 0.15f).graphicsLayer {
                translationX = (kotlin.math.cos(ang) * orbitR.toPx()).toFloat(); translationY = (kotlin.math.sin(ang) * orbitR.toPx()).toFloat()
                alpha = a; val sc = 0.5f + 0.5f * orbit; scaleX = sc; scaleY = sc
            }.border(1.5.dp, Color(ch.color), CircleShape))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.erhanyaman.sari.R.drawable.erhan_logo), "EROAİ",
                Modifier.fillMaxWidth(0.62f).aspectRatio(1f).graphicsLayer {
                    alpha = logo; val sc = 0.3f + 0.7f * logo + 0.04f * kotlin.math.sin(spin / 57f) * logo; scaleX = sc; scaleY = sc; rotationY = (1f - logo) * 90f
                })
            Spacer(Modifier.height(10.dp))
            Row {
                "EROAİ".forEachIndexed { i, ch ->
                    val a = ((text * 6f) - i).coerceIn(0f, 1f)
                    Text(ch.toString(), fontSize = 46.sp, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        modifier = Modifier.graphicsLayer { alpha = a; translationY = (1f - a) * 40f },
                        style = androidx.compose.ui.text.TextStyle(brush = androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color.White, Color(0xFF38BDF8), Color(0xFF1E6BFF))),
                            shadow = androidx.compose.ui.graphics.Shadow(Color(0xFF22D3EE), blurRadius = 24f)))
                }
            }
            Text("Kişisel Yapay Zekâ Asistanın", color = Color.White.copy(alpha = text), fontSize = 16.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(14.dp))
            Waveform(0.3f + 0.6f * text, Gold, Modifier.fillMaxWidth(0.6f).height(40.dp).graphicsLayer { alpha = text })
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
