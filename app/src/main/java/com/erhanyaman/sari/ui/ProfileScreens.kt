package com.erhanyaman.sari.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Balance
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.MedicalServices
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.ai.TextAI
import com.erhanyaman.sari.live.Chip
import kotlinx.coroutines.launch

@Composable
fun Screen(title: String, nav: Nav, trailing: @Composable (() -> Unit)? = null, content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Backdrop()
        Column(Modifier.fillMaxSize().navigationBarsPadding()) {
            ScreenHeader(title, { nav.back() }, trailing)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                content(); Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ProfileCard(vm: MainViewModel, c: Chip, active: Boolean, modifier: Modifier, onPicked: () -> Unit = {}, onLong: () -> Unit) {
    val col = Color(c.color)
    Column(
        modifier.neon(col, 14.dp, glow = active).clip(RoundedCornerShape(14.dp))
            .combinedClickable(onClick = { if (vm.selectCharacter(c)) onPicked() }, onLongClick = onLong).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            Portrait(c, Modifier.fillMaxSize(), RoundedCornerShape(10.dp))
            if (c.premium) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).size(22.dp).background(RealGold, CircleShape), contentAlignment = Alignment.Center) {
                Crown(Color(0xFF3A2400), Modifier.size(14.dp, 10.dp))
            }
            if (active) Icon(Icons.Filled.CheckCircle, "Takılı", tint = col, modifier = Modifier.align(Alignment.TopStart).padding(3.dp).size(20.dp))
        }
        Text(c.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp), maxLines = 1)
        Text(c.subtitle, color = Color(0xFFCFC6CB), fontSize = 10.5.sp, maxLines = 1)
    }
}

@Composable
fun ProfilesScreen(vm: MainViewModel, nav: Nav) {
    val app = vm.app
    val chips by app.chips.chips.collectAsState()
    val active by app.chips.active.collectAsState()
    var tab by remember { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<Chip?>(null) }
    Screen("Ses Profilleri", nav) {
        PillTabs(listOf("Ana Profiller (Ücretsiz)", "Premium Uzmanlar"), tab) { tab = it }
        val free = chips.filter { !it.premium }
        val prem = chips.filter { it.premium }
        if (tab == 0) {
            free.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { ProfileCard(vm, it, it.id == active.id, Modifier.weight(1f), onPicked = { nav.home() }) { editing = it } }
                    repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Star, null, tint = RealGold, modifier = Modifier.size(18.dp))
            Text(" Uzman Profiller (Premium)", color = RealGold, fontWeight = FontWeight.Bold)
        }
        val list = prem.chunked(3)
        list.forEachIndexed { idx, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { ProfileCard(vm, it, it.id == active.id, Modifier.weight(1f), onPicked = { nav.home() }) { editing = it } }
                if (idx == list.lastIndex && row.size < 3) {
                    Column(Modifier.weight((3 - row.size).toFloat()).height(150.dp).neon(NeonPurple, 14.dp).clip(RoundedCornerShape(14.dp)).clickable { nav.go("page:create") },
                        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        Icon(Icons.Filled.Add, null, tint = NeonPurple, modifier = Modifier.size(40.dp))
                        Text("Kendi Sesini Ekle", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Özel profil oluştur", color = Color(0xFFCFC6CB), fontSize = 12.sp)
                    }
                }
            }
        }
        if (prem.size % 3 == 0) NeonRow({ IconGlyph(Icons.Filled.Add, NeonPurple) }, "Kendi Sesini Ekle", "Özel profil oluştur", NeonPurple) { nav.go("page:create") }
        Text("Dokun: karakteri tak. Basılı tut: ad, ses ve karakteri düzenle. Premium uzmanlar Pro/Sınırsız lisansla kullanılır; tanıtımlarını herkes dinleyebilir.",
            color = TextDim, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
    editing?.let { ChipEditDialog(vm, it) { editing = null } }
}

fun expertIcon(id: String): Pair<ImageVector, Color> = when (id) {
    "diyetisyen" -> Icons.Outlined.Spa to Color(0xFF22C55E)
    "falci" -> Icons.Outlined.AutoAwesome to Color(0xFFC026D3)
    "ogretmen" -> Icons.Outlined.MenuBook to Color(0xFF2F80FF)
    "sporcu" -> Icons.Outlined.FitnessCenter to Color(0xFFFF3B30)
    "doktor" -> Icons.Outlined.MedicalServices to Color(0xFF14C8C8)
    "avukat" -> Icons.Outlined.Balance to Color(0xFFC0C6CF)
    "cocuk" -> Icons.Outlined.ChildCare to Color(0xFFFF8A00)
    else -> Icons.Outlined.AutoAwesome to Color(0xFFFF2D55)
}

private val expertSubs = mapOf(
    "diyetisyen" to "Beslenme, diyet, kilo yönetimi", "falci" to "Fal, tarot, rüya analiz ve yorum", "ogretmen" to "Eğitim, anlatım, pratik öğrenme",
    "sporcu" to "Tüm sporlar, antrenman, program", "doktor" to "Sağlık, hastalık, ilaç, ilk yardım", "avukat" to "Hukuk, haklar, sözleşme, danışma",
    "cocuk" to "Oyun, bilmece, şaka, eğlenceli sohbet",
)

@Composable
fun ExpertsScreen(vm: MainViewModel, nav: Nav) {
    val chips by vm.app.chips.chips.collectAsState()
    Screen("Uzman Modüllerim", nav) {
        chips.filter { it.premium || !it.builtin }.forEach { c ->
            val (icon, col) = expertIcon(c.id)
            NeonRow({ IconGlyph(icon, if (c.builtin) col else Color(c.color)) }, c.title.ifBlank { c.name }, expertSubs[c.id] ?: c.subtitle, Color(c.color)) {
                if (vm.selectCharacter(c)) nav.go("chat")
            }
        }
        NeonRow({ IconGlyph(Icons.Outlined.Settings) }, "Uzman Ayarları", "Uzmanların yetki ve davranışları") { nav.go("page:expertsettings") }
        NeonRow({ IconGlyph(Icons.Outlined.AddBox) }, "Yeni Uzman Ekle", "Kendi uzman karakterini oluştur") { nav.go("page:create") }
    }
}

@Composable
fun ExpertSettingsPage(vm: MainViewModel) {
    val s = vm.app.settings
    val tick by s.changes.collectAsState()
    Panel {
        SwitchLine("Otomatik uzman yönlendirme", remember(tick) { s.expertRouting }) { s.expertRouting = it }
        Hint("Açıkken karakterler alan dışı bir soruda uygun uzmanı bulur ve geçiş önerir. Kapalıyken yalnızca alan dışı olduğunu söyler.")
        SwitchLine("Onay sormadan geç", remember(tick) { s.switchWithoutAsking }) { s.switchWithoutAsking = it }
        Hint("Kapalıyken (önerilen) geçişten önce sesli \"evet\" veya ekrandan onay istenir. Premium karakterlere geçişte üyelik her zaman kontrol edilir.")
        SwitchLine("Takip verilerimi Diyetisyen/Sporcu ile paylaş", remember(tick) { s.shareTrackersWithAi }) { s.shareTrackersWithAi = it }
        Hint("Kilo, su ve antrenman özetin yalnızca açıkken ilgili karakterin talimatına eklenir.")
    }
    Panel {
        Body("Uzmanlık sınırları")
        Hint("ERHAN her konuda yardım eder. Diğer karakterler yalnızca kendi alanında cevap verir; alan dışı soruda cevap uydurmaz ve doğru karaktere yönlendirir. Doktor ve Avukat gerçek doktor/avukat değildir; acil durumda 112.")
    }
}

@Composable
fun ConnectionsScreen(vm: MainViewModel, nav: Nav) {
    val ai = vm.app.textAI
    val tick by vm.app.settings.changes.collectAsState()
    var dialog by remember { mutableStateOf<TextAI.Provider?>(null) }
    Screen("Yapay Zeka Bağlantıları", nav) {
        Text("Kullanmak istediğin yapay zekâları bağla", color = Color.White, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        val gpt by vm.app.chatgpt.status.collectAsState()
        val scope = androidx.compose.runtime.rememberCoroutineScope()
        var gptBusy by remember { mutableStateOf(false) }
        ProviderCard("ChatGPT Hesabı", if (gpt.signedIn) "Bağlı: ${gpt.email.ifBlank { gpt.name }}${if (!gpt.planUsage) " (plan kullanımı izni yok)" else ""}"
            else "Resmî \"Sign in with ChatGPT\" ile bağlan (ChatGPT Plus/Pro). API anahtarı gerekmez.", "🤖", Color(0xFFFF2D55), gpt.signedIn && gpt.planUsage) {
            if (gpt.signedIn) vm.app.chatgpt.signOut() else if (!gptBusy) {
                gptBusy = true
                scope.launch {
                    val st = vm.app.chatgpt.signIn()
                    vm.app.inbox.notify(if (st.planUsage) "baglanti" else "hata", "ChatGPT hesabı", st.message)
                    gptBusy = false
                }
            }
        }
        if (gptBusy) Hint("Tarayıcıda OpenAI girişi açıldı. Girişi ve izni tamamladıktan sonra ERHAN AI'ye geri dön.")
        if (gpt.message.isNotBlank()) Hint(gpt.message)
        ProviderCard("ChatGPT (API anahtarı)", "OpenAI API anahtarınla bağla (platform.openai.com). Kullanım OpenAI tarafından ücretlendirilir.", "🔑", Color(0xFFFF2D55), remember(tick, dialog) { ai.key(TextAI.Provider.OPENAI) != null }) { dialog = TextAI.Provider.OPENAI }
        ProviderCard("Google Gemini (API)", "Kendi API anahtarınla bağla. Doğal sesli canlı konuşma için gerekli.", "✦", Color(0xFF7C5CFF), remember(tick, dialog) { ai.connected(TextAI.Provider.GEMINI) }) { nav.go("page:gemini") }
        ProviderCard("Diğer Modeller", "Claude (Anthropic API anahtarı). Llama ve Mistral bu sürümde yok.", "∞", Color(0xFFFF2D55), remember(tick, dialog) { ai.connected(TextAI.Provider.CLAUDE) }) { dialog = TextAI.Provider.CLAUDE }
        SectionTitle("Zeka Motoru (beyin)")
        Column(Modifier.fillMaxWidth().neon(Gold, 16.dp, glow = false).padding(vertical = 4.dp)) {
            val sel = remember(tick) { vm.app.settings.textProvider }
            listOf("openai" to "ChatGPT (Önerilen)", "gemini" to "Gemini", "claude" to "Claude", "auto" to "Otomatik (Duruma göre en uygun)").forEach { (k, t) ->
                val pick = { vm.app.settings.textProvider = k; if (vm.app.voice.active) vm.app.voice.restartForChip() }
                Row(Modifier.fillMaxWidth().clickable { pick() }.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(sel == k, { pick() }, colors = RadioButtonDefaults.colors(selectedColor = Gold))
                    Text(t, color = Color.White)
                }
            }
        }
        Hint("SES MOTORU her zaman Gemini'dir: konuşmanı duyar ve cevabı karakterin kendi sesiyle (ERHAN, LİNA, DEDE…) okur. ZEKA MOTORU değişebilir: ChatGPT veya Claude seçersen sözün Gemini ile metne çevrilir, cevabı seçtiğin motor üretir, yine Gemini karakterin sesiyle okur. Gemini seçiliyse en hızlı yanıtı Gemini Live doğrudan verir. Sesli konuşma için Gemini anahtarı her durumda gereklidir.")
        Hint("Google ile ERHAN AI'ye giriş, Gemini API bağlantısından ayrıdır ve otomatik olarak ChatGPT hesabına erişim sağlamaz. ChatGPT hesabı yalnızca OpenAI'nin resmî giriş ekranıyla bağlanır; şifren veya çerezlerin uygulamaya hiç gelmez.")
    }
    dialog?.let { p -> ProviderKeyDialog(vm, p) { dialog = null } }
}

@Composable
private fun ProviderCard(title: String, sub: String, glyph: String, col: Color, connected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().neon(col, 18.dp).clip(RoundedCornerShape(18.dp)).clickable(onClick = onClick).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) { Text(glyph, fontSize = 34.sp, color = Color.White) }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text(sub, color = Color(0xFFCFC6CB), fontSize = 12.sp, textAlign = TextAlign.Center)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.background(if (connected) Color(0xFF16A34A) else Color(0xFF2A1A40), RoundedCornerShape(14.dp))
                .border(1.dp, if (connected) Color(0xFF22C55E) else Color(0xFF7C5CFF), RoundedCornerShape(14.dp)).padding(horizontal = 22.dp, vertical = 5.dp)) {
                Text(if (connected) "Bağlandı ✓" else "Bağla", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ProviderKeyDialog(vm: MainViewModel, p: TextAI.Provider, onDone: () -> Unit) {
    val ai = vm.app.textAI
    var key by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDone, containerColor = CardFill,
        title = { Text("${p.title} bağlantısı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedTextField(key, { key = it.trim() }, label = { Text("API anahtarı") }, singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
                Hint(when (p) {
                    TextAI.Provider.OPENAI -> "platform.openai.com/api-keys adresinden alınır; kullanım OpenAI tarafından ücretlendirilir."
                    TextAI.Provider.CLAUDE -> "console.anthropic.com adresinden alınır; kullanım Anthropic tarafından ücretlendirilir."
                    else -> ""
                })
                if (ai.connected(p)) androidx.compose.material3.TextButton(onClick = { ai.setKey(p, null); onDone() }) { Text("Bağlantıyı kes", color = Color(0xFFFF8A80)) }
                if (busy) androidx.compose.material3.LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold)
                if (msg.isNotBlank()) Text(msg)
            }
        },
        confirmButton = {
            androidx.compose.material3.Button(enabled = key.length > 15 && !busy, onClick = {
                busy = true
                scope.launch {
                    msg = try {
                        if (p == TextAI.Provider.OPENAI) vm.app.settings.openAiModel = "" else vm.app.settings.claudeModel = ""
                        val r = ai.test(p, key); ai.setKey(p, key); r
                    } catch (e: Exception) { "Bağlanamadı: ${e.message}" }
                    busy = false
                }
            }) { Text("Test et ve kaydet") }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onDone) { Text("Kapat", color = Gold) } },
    )
}
