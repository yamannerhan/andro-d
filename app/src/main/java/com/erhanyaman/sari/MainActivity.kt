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
import com.erhanyaman.sari.ui.SariRoot

class MainActivity : ComponentActivity() {
    private val app get() = application as SariApp

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) app.voice.startListening()
        else app.assistant.submit("__mic_denied__", false)
    }
    private val notifPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    fun startListening() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            app.voice.startListening()
        } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        app.assistant.moveToBack = { runOnUiThread { moveTaskToBack(true) } }
        app.voice.onResult = { text -> app.assistant.submit(text, true) }
        app.voice.onError = { msg -> app.assistant.submit("__voice_error__:$msg", false) }
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { SariRoot(activity = this) }
        handleIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(i: Intent?) {
        when (i?.action) {
            "com.erhanyaman.sari.LISTEN" -> startListening()
            "com.erhanyaman.sari.CAPTURE" -> startListening()
        }
    }

    override fun onResume() {
        super.onResume()
        app.inForeground = true
    }

    override fun onPause() {
        super.onPause()
        app.inForeground = false
        app.voice.stopListening()
    }
}
