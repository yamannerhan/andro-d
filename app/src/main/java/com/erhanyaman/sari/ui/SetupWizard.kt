package com.erhanyaman.sari.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.phone.Incoming
import com.erhanyaman.sari.vision.SariAccessibilityService
import kotlinx.coroutines.delay

/**
 * Sesli Turkce kurulum sihirbazi. Android, izinlerin kullanicinin dokunusuyla verilmesini zorunlu tutar
 * (uygulama kendi kendine izin veremez); sihirbaz her adimi sesle anlatir, dogru ekrani acar ve izin
 * verilince kendiliginden sonraki adima gecer.
 */
@Composable
fun SetupWizard(vm: MainViewModel, activity: MainActivity, onDone: () -> Unit) {
    val app = vm.app
    val ctx = LocalContext.current
    data class Step(val title: String, val say: String, val done: (Context) -> Boolean, val open: () -> Unit)

    val runtime = buildList {
        add(Manifest.permission.RECORD_AUDIO); add(Manifest.permission.READ_CONTACTS); add(Manifest.permission.CALL_PHONE)
        add(Manifest.permission.READ_CALL_LOG); add(Manifest.permission.READ_PHONE_STATE); add(Manifest.permission.ANSWER_PHONE_CALLS)
        add(Manifest.permission.ACCESS_COARSE_LOCATION); add(Manifest.permission.ACCESS_FINE_LOCATION)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }
    fun granted(c: Context, p: String) = ContextCompat.checkSelfPermission(c, p) == PackageManager.PERMISSION_GRANTED
    var tick by remember { mutableIntStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    fun open(i: Intent) = runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }

    val steps = listOf(
        Step("Temel izinler", "Kuruluma başlıyoruz. Şimdi ekrana gelen her izin sorusunda İzin ver ya da Uygulamayı kullanırken seçeneğine dokun: mikrofon, rehber, arama, arama kaydı, konum ve bildirimler.",
            { c -> runtime.all { granted(c, it) } }) { launcher.launch(runtime.toTypedArray()) },
        Step("Bildirim erişimi (mesajları okuma)", "Şimdi açılan listede EROAİ'yi bul, anahtarı aç ve İzin ver'e dokun. Sonra geri tuşuna bas.",
            { c -> Incoming.hasListenerAccess(c) }) { open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
        Step("Erişilebilirlik (ekrana dokunma)", "Şimdi açılan ekranda Yüklü uygulamalar ya da İndirilen uygulamalar bölümünde EROAİ Ekran Asistanı'nı bul ve aç. Gri görünüyorsa önce uygulama bilgisinden kısıtlanmış ayarlara izin ver. Sonra geri dön.",
            { c -> SariAccessibilityService.isEnabled(c) }) { open(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
        Step("Arka planda çalışma (pil)", "Şimdi çıkan soruda İzin ver'e dokun. Böylece arka planda kesintisiz çalışırım.",
            { c -> (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName) }) {
            open(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)))
        },
        Step("Güncellemeleri kurma", "Şimdi açılan ekranda Bu kaynaktan izin ver anahtarını aç ve geri dön. Böylece güncellemeleri kendim kurabilirim.",
            { c -> c.packageManager.canRequestPackageInstalls() }) { app.updater.openInstallPermission() },
        Step("Kullanım erişimi", "Son adım. Açılan listede EROAİ'yi bul, kullanım erişimine izin ver ve geri dön.",
            { _ -> app.phone.hasUsageAccess() }) { app.phone.openSettings("kullanim") },
    )
    val status = remember(tick) { steps.map { it.done(ctx) } }
    var current by remember { mutableIntStateOf(-1) }
    var running by remember { mutableStateOf(false) }

    fun say(t: String) { app.voice.announce(t) }

    // Ayarlardan donunce kontrol et ve siradaki adima gec
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) tick++ }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(tick, running) {
        if (!running) return@LaunchedEffect
        delay(600)
        val next = steps.indices.firstOrNull { !steps[it].done(ctx) }
        if (next == null) {
            running = false; current = -1
            say("Harika, kurulum tamamlandı. Artık her şey hazır. Benimle konuşabilirsin.")
            delay(3500); if (app.settings.autoListen) activity.startVoice()
            return@LaunchedEffect
        }
        if (next != current) {
            current = next
            say(steps[next].say)
            delay(2500)
            steps[next].open()
        }
    }

    Hint("Tam Yetki: Sihirbazı başlat, tüm izinler sırayla açılır. Android güvenliği gereği izinleri uygulama kendisi veremez; her adımda senin bir dokunuşun gerekir. Sihirbaz ne yapacağını sesle söyler, doğru ekranı açar ve izin verdiğinde kendiliğinden sonraki adıma geçer.")
    Panel {
        steps.forEachIndexed { i, st ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (status[i]) "✅" else if (i == current) "👉" else "⬜", fontSize = 20.sp)
                Spacer(Modifier.size(10.dp))
                Text(st.title, color = if (status[i]) Color(0xFF6BE38A) else Color.White, fontWeight = if (i == current) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                if (!status[i]) Text("Aç", color = Gold, modifier = Modifier.background(Color(0x22F5B942), RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 5.dp)
                    .clickable { current = i; st.open() })
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (status.all { it }) {
            Text("Tüm izinler verildi ✓", color = Color(0xFF6BE38A), fontWeight = FontWeight.Bold)
            OutlineButton("Bitir") { onDone() }
        } else OutlineButton(if (running) "Sihirbaz çalışıyor…" else "Sesli kurulumu başlat") {
            if (!running) { if (app.voice.active) app.voice.stop(sound = false); running = true; current = -1; tick++ }
        }
    }
}
