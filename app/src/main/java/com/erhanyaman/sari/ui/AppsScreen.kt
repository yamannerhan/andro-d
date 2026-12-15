package com.erhanyaman.sari.ui

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.erhanyaman.sari.apps.InstalledApp
import com.erhanyaman.sari.memory.AppAlias
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppIcon(vm: MainViewModel, pkg: String) {
    var bmp by remember(pkg) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(pkg) {
        bmp = withContext(Dispatchers.IO) { runCatching { vm.app.apps.icon(pkg)?.toBitmap(96, 96)?.asImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
        bmp?.let { Image(it, null, Modifier.size(40.dp)) }
    }
}

@Composable
fun AppsScreen(vm: MainViewModel) {
    var tab by remember { mutableIntStateOf(0) }
    val registered by vm.app.db.dao().appsFlow().collectAsState(initial = emptyList())
    var installed by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<AppAlias?>(null) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { installed = vm.app.apps.installed() }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
            Tab(tab == 0, { tab = 0 }, text = { Text("Tanıtılanlar (${registered.size})") })
            Tab(tab == 1, { tab = 1 }, text = { Text("Yüklü (${installed.size})") })
        }
        if (tab == 0) {
            if (registered.isEmpty()) {
                Text("Henüz uygulama tanıtılmadı. \"Yüklü\" sekmesinden bir uygulama seçip ERHAN AI'ye bir ad verin. " +
                    "Örneğin YouTube Vanced'ı \"YouTube\" adıyla kaydederseniz \"YouTube'u aç\" dediğinizde gerçek paketi açarım.",
                    Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(registered, key = { it.id }) { a ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(vm, a.packageName)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(a.sariName, fontWeight = FontWeight.Bold)
                                    if (a.isDefault) Icon(Icons.Filled.Star, "Varsayılan", Modifier.size(16.dp).padding(start = 4.dp), tint = MaterialTheme.colorScheme.primary)
                                }
                                Text("${a.realLabel} · ${a.packageName}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (a.aliases.isNotBlank()) Text("Diğer adlar: ${a.aliases}", style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { vm.app.apps.launch(a.packageName) }) { Icon(Icons.Filled.PlayArrow, "Aç") }
                            IconButton(onClick = { editing = a }) { Icon(Icons.Filled.Edit, "Düzenle") }
                            IconButton(onClick = { scope.launch { vm.app.db.dao().deleteApp(a) } }) { Icon(Icons.Filled.Delete, "Sil") }
                        }
                    }
                }
            }
        } else {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(12.dp), leadingIcon = { Icon(Icons.Filled.Search, null) },
                placeholder = { Text("Uygulama ara") }, singleLine = true, shape = MaterialTheme.shapes.large)
            val filtered = installed.filter { query.isBlank() || it.label.contains(query, true) || it.packageName.contains(query, true) }
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
                items(filtered, key = { it.packageName }) { a ->
                    Row(Modifier.fillMaxWidth().clickable {
                        editing = AppAlias(packageName = a.packageName, realLabel = a.label, sariName = a.label)
                    }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(vm, a.packageName)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.label)
                            Text(a.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (registered.any { it.packageName == a.packageName }) Text("Tanıtıldı", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
    editing?.let { a ->
        AppEditDialog(a, onDismiss = { editing = null }) { saved ->
            scope.launch { vm.app.apps.save(saved); editing = null; tab = 0 }
        }
    }
}

@Composable
fun AppEditDialog(a: AppAlias, onDismiss: () -> Unit, onSave: (AppAlias) -> Unit) {
    var name by remember { mutableStateOf(a.sariName) }
    var aliases by remember { mutableStateOf(a.aliases) }
    var commands by remember { mutableStateOf(a.commands) }
    var def by remember { mutableStateOf(a.isDefault) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Uygulamayı ERHAN AI'ye tanıt") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Gerçek uygulama: ${a.realLabel}\nPaket: ${a.packageName}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(name, { name = it }, label = { Text("Kısa ad") }, singleLine = true)
                OutlinedTextField(aliases, { aliases = it }, label = { Text("Alternatif adlar (virgülle)") })
                OutlinedTextField(commands, { commands = it }, label = { Text("Özel komutlar (virgülle)") })
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(def, { def = it })
                    Text("Bu ad için varsayılan uygulama")
                }
            }
        },
        confirmButton = { Button(onClick = { onSave(a.copy(sariName = name.trim(), aliases = aliases.trim(), commands = commands.trim(), isDefault = def)) }, enabled = name.isNotBlank()) { Text("Kaydet") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Vazgeç") } },
    )
}
