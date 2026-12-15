package com.erhanyaman.sari.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.memory.ChatMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val chip by app.chips.active.collectAsState()
    val msgs by androidx.compose.runtime.remember(chip.id) { app.db.dao().messagesFlow(chip.id) }.collectAsState(initial = emptyList())
    var input by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    val tick by app.settings.changes.collectAsState()
    val provider = androidx.compose.runtime.remember(tick, msgs.size) { app.textAI.active() }
    LaunchedEffect(msgs.size, vm.streaming.length / 200) { val n = list.layoutInfo.totalItemsCount; if (n > 0) list.scrollToItem(n - 1) }
    LaunchedEffect(vm.pendingPrompt) { if (vm.pendingPrompt.isNotBlank()) { val p = vm.pendingPrompt; vm.pendingPrompt = ""; vm.sendChat(p) } }
    val ring = Color(chip.color)

    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding()) {
            ScreenHeader("Sohbet", { nav.back() }) {
                Icon(Icons.Outlined.History, "Geçmiş", tint = Color.White, modifier = Modifier.size(28.dp).clickable { nav.go("page:history") })
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).neon(ring, 16.dp).clip(RoundedCornerShape(16.dp)).clickable { nav.go("profiles") }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Portrait(chip, Modifier.size(46.dp).border(2.dp, ring, CircleShape))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (chip.id == "erhan") "ERHAN AI" else chip.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text(if (provider != null) "Çevrimiçi • ${chip.title} • ${provider.title}" else "Bağlantı yok • Ayarlar > Hesap ve Bağlantılar", color = Color(0xFFCFC6CB), fontSize = 12.sp)
                }
            }
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = list, contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (msgs.isEmpty()) item {
                    Text("Merhaba ${app.settings.userName}! ${chip.name} burada. Bir şey sor ya da aşağıdan hızlı bir başlık seç.", color = Color(0xFFCFC6CB), modifier = Modifier.padding(16.dp))
                }
                items(msgs.takeLast(150), key = { it.id }) { m -> Bubble(m) }
                vm.suggested?.let { s ->
                    item {
                        Row(Modifier.fillMaxWidth().neon(Color(s.color), 16.dp).clip(RoundedCornerShape(16.dp)).clickable {
                            val q = msgs.lastOrNull { it.role == "user" }?.text.orEmpty()
                            if (vm.selectCharacter(s)) { vm.suggested = null; vm.sendChat(q) }
                        }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Portrait(s, Modifier.size(40.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Bu konu ${s.name} karakterinin alanı. ${if (vm.canUse(s)) "Geçmek için dokun." else "Premium gerektirir."}", color = Color.White, modifier = Modifier.weight(1f))
                        }
                    }
                }
                if (vm.chatBusy) item {
                    Text(vm.streaming.ifBlank { "${chip.name} yazıyor…" }, color = Color.White, fontSize = 15.5.sp, lineHeight = 21.sp,
                        modifier = Modifier.widthIn(max = 360.dp).neon(Color(0xFF6E6470), 18.dp, glow = false).padding(12.dp))
                }
                if (vm.chatError.isNotBlank()) item { Text(vm.chatError, color = Color(0xFFFF8A80)) }
            }
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (msgs.size < 4) listOf("🏋️" to "Antrenman Planı", "🥗" to "Diyet Planı", "💜" to "Sağlık Önerisi").forEach { (e, t) ->
                    Row(Modifier.fillMaxWidth().neon(Gold, 12.dp).clip(RoundedCornerShape(12.dp)).clickable { vm.sendChat("Bugün için bana bir ${t.lowercase(Locale("tr"))} hazırlar mısın?") }
                        .padding(horizontal = 14.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(e, fontSize = 18.sp); Spacer(Modifier.width(12.dp)); Text(t, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); Text("›", color = Color.White, fontSize = 20.sp)
                    }
                }
                Waveform(if (vm.chatBusy) 0.8f else 0.15f, Gold, Modifier.fillMaxWidth().height(if (vm.chatBusy) 46.dp else 26.dp))
            }
            Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).height(52.dp).neon(Gold, 26.dp, glow = false).padding(start = 18.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        if (input.isEmpty()) Text("Mesaj yaz...", color = Color(0xFF9A8F95), fontSize = 16.sp)
                        BasicTextField(input, { input = it }, textStyle = TextStyle(color = Color.White, fontSize = 16.sp), cursorBrush = SolidColor(Gold), maxLines = 4,
                            keyboardOptions = KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { vm.sendChat(input); input = "" }), modifier = Modifier.fillMaxWidth())
                    }
                    Box(Modifier.size(40.dp).background(Brush.linearGradient(listOf(Gold, NeonPurple)), CircleShape).clip(CircleShape)
                        .clickable { vm.sendChat(input); input = "" }, contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.Send, "Gönder", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    val mine = m.role == "user"
    val ctx = LocalContext.current
    val clip = androidx.compose.ui.platform.LocalClipboardManager.current
    var copied by androidx.compose.runtime.remember { mutableStateOf(false) }
    val time = SimpleDateFormat("HH:mm", Locale("tr")).format(Date(m.time))
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier.widthIn(max = if (mine) 310.dp else 360.dp)
                .then(if (mine) Modifier.background(Brush.linearGradient(listOf(Gold, Gold.copy(alpha = 0.75f))), RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                else Modifier.neon(Color(0xFF6E6470), 18.dp, glow = false))
                .padding(12.dp),
        ) {
            SelectionContainer { Text(if (mine) androidx.compose.ui.text.AnnotatedString(m.text) else RichText.render(m.text, Gold), color = Color.White, fontSize = 15.5.sp, lineHeight = 21.sp) }
            if (m.sources.isNotBlank()) {
                Text("Kaynaklar", color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                m.sources.lines().filter { '\t' in it }.forEachIndexed { i, l ->
                    val (title, url) = l.split('\t', limit = 2)
                    Text("${i + 1}. $title", color = Color(0xFFB9A8FF), fontSize = 12.sp, textDecoration = TextDecoration.Underline,
                        modifier = Modifier.clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } })
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                if (!mine) {
                    val plain = RichText.plain(m.text)
                    Text(if (copied) "✓ Kopyalandı" else "📋 Kopyala", color = Gold, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        clip.setText(androidx.compose.ui.text.AnnotatedString(plain)); copied = true
                    }.padding(horizontal = 6.dp, vertical = 4.dp))
                    Text("↗ Paylaş", color = Gold, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        runCatching { ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, plain), "Paylaş")) }
                    }.padding(horizontal = 6.dp, vertical = 4.dp))
                    Text("🖨 Yazdır", color = Gold, fontSize = 12.5.sp, modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable {
                        RichText.print(ctx, m.text)
                    }.padding(horizontal = 6.dp, vertical = 4.dp))
                }
                Spacer(Modifier.weight(1f))
                Text(time, color = Color.White.copy(alpha = 0.7f), fontSize = 11.sp)
            }
        }
    }
}
