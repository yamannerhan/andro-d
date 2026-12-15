package com.erhanyaman.sari.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.voice.VoiceState

@Composable
fun SariOrb(state: VoiceState, level: Float, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "orb")
    val spin by t.animateFloat(0f, 360f, infiniteRepeatable(tween(if (state == VoiceState.PROCESSING) 1400 else 9000, easing = LinearEasing)), label = "spin")
    val breathe by t.animateFloat(0.94f, 1.04f, infiniteRepeatable(tween(2200), RepeatMode.Reverse), label = "breathe")
    val react by animateFloatAsState(if (state == VoiceState.LISTENING) 1f + (level.coerceIn(0f, 10f) / 40f) else 1f, label = "react")
    val gold = MaterialTheme.colorScheme.primary
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension / 2f
            val s = breathe * react
            drawCircle(Brush.radialGradient(listOf(gold.copy(alpha = 0.35f), Color.Transparent), center, r * 1.0f * s), r * s)
            drawCircle(gold.copy(alpha = 0.9f), r * 0.62f * s, style = Stroke(width = 4.dp.toPx()))
            for (k in 0 until 3) {
                val a = Math.toRadians((spin + k * 120).toDouble())
                val rr = r * 0.78f * s
                drawCircle(gold, 4.dp.toPx(), Offset(center.x + (rr * Math.cos(a)).toFloat(), center.y + (rr * Math.sin(a)).toFloat()))
            }
            drawArc(gold.copy(alpha = 0.55f), spin, 110f, false, topLeft = Offset(center.x - r * 0.72f * s, center.y - r * 0.72f * s),
                size = androidx.compose.ui.geometry.Size(r * 1.44f * s, r * 1.44f * s), style = Stroke(width = 2.dp.toPx()))
        }
        Text("S", fontSize = 64.sp, fontWeight = FontWeight.Black, color = gold)
    }
}

fun stateText(s: VoiceState, busy: Boolean) = when {
    s == VoiceState.LISTENING -> "Dinliyorum…"
    s == VoiceState.SPEAKING -> "Konuşuyorum"
    s == VoiceState.PROCESSING || busy -> "İşleniyor…"
    else -> "Hazır"
}

@Composable
fun HomeScreen(vm: MainViewModel, activity: MainActivity) {
    val app = vm.app
    val state by app.voice.state.collectAsState()
    val level by app.voice.rms.collectAsState()
    val partial by app.voice.partial.collectAsState()
    val busy by app.assistant.busy.collectAsState()
    val status by vm.phoneStatus.collectAsState()
    val lic by app.license.status.collectAsState()
    val tick by app.settings.changes.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(Unit) { vm.refreshStatus() }
    LaunchedEffect(busy) { if (!busy) vm.refreshStatus() }
    val gemini = remember(tick) { app.gemini.isConfigured }
    val model = remember(tick) { app.settings.model }
    val last = remember(tick) { app.settings.lastCommand }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("SARI", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary, letterSpacing = 6.sp)
        Text("AI MOBILE PRO · ERHAN YAMAN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, letterSpacing = 2.sp)
        Spacer(Modifier.height(12.dp))
        SariOrb(state, level, Modifier.size(230.dp))
        Text(stateText(state, busy), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        if (state == VoiceState.LISTENING && partial.isNotBlank()) {
            Text("“$partial”", textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(18.dp))
        FilledIconButton(
            onClick = {
                when (state) {
                    VoiceState.LISTENING -> app.voice.stopListening()
                    VoiceState.SPEAKING -> app.voice.stopSpeaking()
                    else -> activity.startListening()
                }
            },
            modifier = Modifier.size(92.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
        ) {
            Icon(if (state == VoiceState.LISTENING || state == VoiceState.SPEAKING) Icons.Filled.Stop else Icons.Filled.Mic, "Mikrofon", Modifier.size(42.dp), tint = MaterialTheme.colorScheme.onPrimary)
        }
        Spacer(Modifier.height(18.dp))
        OutlinedTextField(
            value = input, onValueChange = { input = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Komut yazın… (örn. YouTube'u aç)") },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { vm.send(input); input = "" }),
            trailingIcon = { IconButton(onClick = { vm.send(input); input = "" }) { Icon(Icons.AutoMirrored.Filled.Send, "Gönder", tint = MaterialTheme.colorScheme.primary) } },
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            AssistChip(onClick = {}, label = { Text(if (gemini) "Gemini bağlı" else "Gemini yok") },
                colors = AssistChipDefaults.assistChipColors(labelColor = if (gemini) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error))
            AssistChip(onClick = {}, label = { Text(if (lic.valid) "Lisans: ${lic.tier}" else "Lisans yok") },
                colors = AssistChipDefaults.assistChipColors(labelColor = if (lic.valid) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error))
        }
        Spacer(Modifier.height(10.dp))
        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoLine("Model", if (gemini) model.ifBlank { "otomatik seçilecek" } else "—")
                InfoLine("Son komut", last.ifBlank { "—" })
                InfoLine("Telefon", status.ifBlank { "—" })
            }
        }
    }
}

@Composable
fun InfoLine(k: String, v: String) {
    Row {
        Text("$k: ", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(v, style = MaterialTheme.typography.bodyMedium)
    }
}
