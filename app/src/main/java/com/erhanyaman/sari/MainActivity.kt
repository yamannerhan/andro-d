package com.erhanyaman.sari

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.erhanyaman.sari.ui.ErhanAiApp

class MainActivity : ComponentActivity() {
    private val app get() = application as SariApp
    private var resumeOnReturn = false

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) app.voice.start()
    }
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun startVoice() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) app.voice.start()
        else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun toggleVoice() = if (app.voice.active) app.voice.stop() else startVoice()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Ses tuslari her zaman medya sesini (asistan, efektler, fon, radyo) ayarlar
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        app.tools.moveToBack = { runOnUiThread { moveTaskToBack(true) } }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { ErhanAiApp(activity = this) }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Ekrani uyandirir ve sistemin kendi kilit acma ekranini (parmak izi/yuz/sifre) getirir. Sifreyi uygulama girmez. */
    private fun unlockRequest() {
        if (Build.VERSION.SDK_INT < 27) {
            @Suppress("DEPRECATION")
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or android.view.WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD)
            return
        }
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        val km = getSystemService(android.app.KeyguardManager::class.java)
        if (!km.isKeyguardLocked) { setShowWhenLocked(false); return }
        km.requestDismissKeyguard(this, object : android.app.KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() { setShowWhenLocked(false) }
            override fun onDismissCancelled() { setShowWhenLocked(false) }
            override fun onDismissError() { setShowWhenLocked(false) }
        })
    }

    private fun handleIntent(i: Intent?) {
        when (i?.action) {
            "com.erhanyaman.sari.LISTEN", "com.erhanyaman.sari.CAPTURE" -> if (!app.voice.active) startVoice()
            "com.erhanyaman.sari.UNLOCK" -> unlockRequest()
        }
    }

    override fun onStart() {
        super.onStart()
        app.inForeground = true
        app.ambience.playForChip(app.chips.active.value.id)
        app.feed.onForeground()
        com.erhanyaman.sari.data.Usage.heartbeat(app)
        if (app.settings.instantPush) com.erhanyaman.sari.data.PushService.start(this) else app.push.start()
        if (resumeOnReturn) { resumeOnReturn = false; startVoice() }
    }

    override fun onDestroy() {
        // Kullanici uygulamayi kapattiysa (geri tusu / son uygulamalardan kaydirma) her sey durur; kendiliginden yeniden acilmaz
        if (isFinishing && !isChangingConfigurations) {
            resumeOnReturn = false
            runCatching { app.voice.stop(sound = false) }
            runCatching { app.music.stopBackground() }
            runCatching { app.ambience.stop() }
        }
        super.onDestroy()
    }

    override fun onStop() {
        super.onStop()
        app.inForeground = false
        if (!app.voice.active && !isChangingConfigurations) app.ambience.stop()
        app.feed.onBackground()
        if (!app.settings.instantPush) app.push.stop()
        // "Arka planda dinlemeye devam et" kapaliysa uygulamadan cikinca dinleme biter, donunce kendiliginden acilir.
        if (!app.settings.backgroundListen && app.voice.active && !isChangingConfigurations) {
            resumeOnReturn = true
            app.voice.stop(sound = false)
        }
    }
}
