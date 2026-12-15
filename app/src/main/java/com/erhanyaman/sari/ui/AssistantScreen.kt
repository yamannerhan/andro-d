package com.erhanyaman.sari.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.memory.ChatMessage
import com.erhanyaman.sari.voice.VoiceState

@Composable
fun AssistantScreen(vm: MainViewModel, activity: MainActivity) {
    val msgs by vm.messages.collectAsState(initial = emptyList())
    val busy by vm.app.assistant.busy.collectAsState()
    val state by vm.app.voice.state.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(msgs.size) { if (msgs.isNotEmpty()) list.animateScrollToItem(msgs.size - 1) }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp, 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Asistan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(stateText(state, busy), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { vm.clearChat() }) { Icon(Icons.Filled.DeleteSweep, "Sohbeti temizle") }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.primary)
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (msgs.isEmpty()) item {
                Text("Merhaba, ben SARI. Bir şey söyleyin veya yazın. \"Yardım\" yazarak komutları görebilirsiniz.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            }
            items(msgs, key = { it.id }) { m -> Bubble(m) }
        }
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text("Mesaj…") }, shape = MaterialTheme.shapes.large, maxLines = 4)
            IconButton(onClick = { vm.send(input); input = "" }, enabled = input.isNotBlank()) {
                Icon(Icons.AutoMirrored.Filled.Send, "Gönder", tint = MaterialTheme.colorScheme.primary)
            }
            FilledIconButton(
                onClick = { if (state == VoiceState.LISTENING) vm.app.voice.stopListening() else activity.startListening() },
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = MaterialTheme.colorScheme.primary),
                modifier = Modifier.size(52.dp),
            ) { Icon(if (state == VoiceState.LISTENING) Icons.Filled.Stop else Icons.Filled.Mic, "Mikrofon", tint = MaterialTheme.colorScheme.onPrimary) }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    val ctx = LocalContext.current
    val mine = m.role == "user"
    val system = m.role == "system"
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = 330.dp)
                .background(
                    when { mine -> MaterialTheme.colorScheme.primary; system -> MaterialTheme.colorScheme.surfaceVariant; else -> MaterialTheme.colorScheme.surface },
                    RoundedCornerShape(18.dp, 18.dp, if (mine) 4.dp else 18.dp, if (mine) 18.dp else 4.dp),
                )
                .padding(12.dp),
        ) {
            if (!mine && !system) Text("SARI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
            SelectionContainer {
                Text(m.text, color = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                    style = if (system) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium)
            }
            if (m.sources.isNotBlank()) {
                Spacer(Modifier.padding(top = 6.dp))
                Text("Kaynaklar", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                m.sources.lines().filter { it.contains('\t') }.forEachIndexed { i, line ->
                    val (title, url) = line.split('\t', limit = 2)
                    Text("${i + 1}. $title", style = MaterialTheme.typography.bodySmall, textDecoration = TextDecoration.Underline,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }.padding(vertical = 2.dp))
                }
            }
        }
    }
}
