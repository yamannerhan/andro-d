package com.erhanyaman.sari.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.erhanyaman.sari.MainActivity
import com.erhanyaman.sari.command.Level
import com.erhanyaman.sari.update.Updater
import kotlinx.coroutines.launch

private data class Tab(val title: String, val icon: ImageVector)

@Composable
fun SariRoot(activity: MainActivity) {
    val vm: MainViewModel = viewModel()
    val app = vm.app
    val settingsTick by app.settings.changes.collectAsState()
    SariTheme(mode = remember(settingsTick) { app.settings.theme }) {
        var tab by rememberSaveable { mutableIntStateOf(0) }
        val tabs = listOf(Tab("Ana Sayfa", Icons.Filled.Home), Tab("Asistan", Icons.Filled.Forum), Tab("Uygulamalar", Icons.Filled.Apps), Tab("Ayarlar", Icons.Filled.Settings))
        val update by app.updater.state.collectAsState()
        val scope = rememberCoroutineScope()

        LaunchedEffect(Unit) {
            if (app.settings.autoUpdateCheck) {
                val s = app.updater.check()
                if (s is Updater.State.Available) app.voice.speak("SARI için yeni bir güncelleme var. Ayarlar, güncelleme bölümünden yükleyebilirsiniz.")
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            bottomBar = {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i, onClick = { tab = i },
                            icon = { Icon(t.icon, contentDescription = t.title) },
                            label = { Text(t.title) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            },
        ) { pad ->
            Column(Modifier.fillMaxSize().padding(pad)) {
                (update as? Updater.State.Available)?.let { s ->
                    Card(
                        Modifier.fillMaxWidth().padding(12.dp, 8.dp, 12.dp, 0.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.SystemUpdate, null, tint = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(10.dp))
                            Text("Yeni sürüm: ${s.r.tag}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { tab = 3; settingsPageRequest.value = "update" }) {
                                Text("Güncelle", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                when (tab) {
                    0 -> HomeScreen(vm, activity)
                    1 -> AssistantScreen(vm, activity)
                    2 -> AppsScreen(vm)
                    else -> SettingsScreen(vm, activity)
                }
            }
        }
        PendingDialog(vm)
        ChoiceDialog(vm)
    }
}

/** Ayarlar'da belirli sayfayi acmak icin (guncelleme bandi). */
val settingsPageRequest = mutableStateOf<String?>(null)

@Composable
fun PendingDialog(vm: MainViewModel) {
    val p by vm.app.assistant.pending.collectAsState()
    val action = p ?: return
    var typed by remember(action) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { },
        icon = { Icon(Icons.Filled.Shield, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(action.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(action.level.title, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                action.details.forEach { (k, v) ->
                    Column {
                        Text(k, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(v, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Spacer(Modifier.height(4.dp))
                if (action.level == Level.HIGH) {
                    Text("Onaylamak için ONAYLIYORUM yazın:")
                    OutlinedTextField(typed, { typed = it }, singleLine = true)
                } else {
                    Text("Sesli olarak \"Evet\" veya \"İptal\" diyebilirsiniz.", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(onClick = { vm.app.assistant.confirmFromUi(typed) }, enabled = action.level != Level.HIGH || typed.trim().equals("ONAYLIYORUM", true)) {
                Text("Onayla")
            }
        },
        dismissButton = { TextButton(onClick = { vm.app.assistant.cancelFromUi() }) { Text("İptal") } },
    )
}

@Composable
fun ChoiceDialog(vm: MainViewModel) {
    val c by vm.app.assistant.choice.collectAsState()
    val req = c ?: return
    AlertDialog(
        onDismissRequest = { vm.app.assistant.dismissChoice() },
        title = { Text("Seçim gerekli") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(req.question)
                req.options.forEachIndexed { i, o ->
                    TextButton(onClick = { vm.app.assistant.pickFromUi(i) }, modifier = Modifier.fillMaxWidth()) {
                        Text("${i + 1}. $o", Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = { vm.app.assistant.dismissChoice() }) { Text("Vazgeç") } },
    )
}
