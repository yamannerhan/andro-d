package com.erhanyaman.sari.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.data.Audius
import com.erhanyaman.sari.data.Backup
import kotlinx.coroutines.launch

private val MBlue = Color(0xFF008CFF)
private val MCyan = Color(0xFF00D9FF)
private val MCard = Color(0xFF071629)

/** ERO FM Müzik: Audius'ta sarki/sanatci/album arama, calma, favori, calma listesi, izinli indirme. */
@Composable
fun MusicPage(vm: MainViewModel) {
    val app = vm.app
    val scope = rememberCoroutineScope()
    val st by app.music.state.collectAsState()
    var q by remember { mutableStateOf("") }
    var tab by remember { mutableIntStateOf(0) } // 0 sarki, 1 sanatci, 2 album, 3 kutuphanem
    var tracks by remember { mutableStateOf<List<Audius.Track>?>(null) }
    var artists by remember { mutableStateOf<List<Audius.Artist>?>(null) }
    var albums by remember { mutableStateOf<List<Audius.Album>?>(null) }
    var loading by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var lib by remember { mutableIntStateOf(0) }
    var listFor by remember { mutableStateOf<Audius.Track?>(null) }
    LaunchedEffect(Unit) { if (tracks == null) { loading = true; tracks = Audius.trending(app); loading = false } }
    fun search() { if (q.isBlank()) return; loading = true; msg = ""
        scope.launch {
            when (tab) { 1 -> artists = Audius.searchArtists(app, q); 2 -> albums = Audius.searchAlbums(app, q); else -> { tab = 0; tracks = Audius.searchTracks(app, q) } }
            if ((tab == 0 && tracks == null) || (tab == 1 && artists == null) || (tab == 2 && albums == null)) msg = "Müzik servisine ulaşılamadı. İnternet bağlantını kontrol et."
            loading = false
        }
    }
    NowPlayingCard(app)
    Column(Modifier.fillMaxWidth().background(MCard, RoundedCornerShape(18.dp)).border(1.dp, MBlue.copy(alpha = 0.6f), RoundedCornerShape(18.dp)).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(q, { q = it }, label = { Text("Şarkı, sanatçı veya albüm ara") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { search() }),
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = androidx.compose.ui.text.input.ImeAction.Search))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("🎵 Şarkılar", "🎤 Sanatçılar", "💿 Albümler", "❤️ Kütüphanem").forEachIndexed { i, t -> MPill(t, tab == i) { tab = i; if (i < 3 && q.isNotBlank()) search() } }
        }
        if (q.isNotBlank() && tab < 3) Text("Ara", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(MBlue, MCyan)), RoundedCornerShape(12.dp)).clickable { search() }.padding(10.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
    if (msg.isNotBlank()) Hint(msg)
    if (st.error.isNotBlank()) Text("⚠️ ${st.error}", color = Color(0xFFFF6B7A), fontSize = 13.sp)
    if (loading) Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = MCyan) }
    key(lib) {
        when (tab) {
            0 -> tracks?.let { l -> if (l.isEmpty()) Hint("Sonuç yok.") else { if (q.isBlank()) Text("🔥 Audius'ta trend", color = MCyan, fontWeight = FontWeight.Bold); l.forEachIndexed { i, t -> TrackRow(app, t, st.track?.id == t.id, { app.music.playList(l, i) }, { lib++ }, { listFor = t }) } } }
            1 -> artists?.forEach { a -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { scope.launch { loading = true; tracks = Audius.artistTracks(app, a.id); tab = 0; loading = false } }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                NetImage(app, a.pic, Modifier.size(46.dp).clip(CircleShape)); Column(Modifier.padding(start = 10.dp)) { Text(a.name, color = Color.White, fontWeight = FontWeight.SemiBold); Text("@${a.handle} · ${a.tracks} parça", color = TextDim, fontSize = 12.sp) } } }
            2 -> albums?.forEach { al -> Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { scope.launch { loading = true; tracks = Audius.albumTracks(app, al.id); tab = 0; loading = false } }.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                NetImage(app, al.art, Modifier.size(52.dp).clip(RoundedCornerShape(8.dp))); Column(Modifier.padding(start = 10.dp)) { Text(al.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1); Text("${if (al.isAlbum) "Albüm" else "Çalma listesi"} · ${al.artist} · ${al.count} parça", color = TextDim, fontSize = 12.sp) } } }
            else -> {
                val favs = Audius.favorites(app); val dl = Audius.downloaded(app); val lists = Audius.playlists(app)
                Text("⭐ Favoriler (${favs.size})", color = MCyan, fontWeight = FontWeight.Bold)
                if (favs.isEmpty()) Hint("Parçaların yanındaki yıldıza dokunarak favorilere ekle.")
                favs.forEachIndexed { i, t -> TrackRow(app, t, st.track?.id == t.id, { app.music.playList(favs, i) }, { lib++ }, { listFor = t }) }
                Text("📱 Telefona indirilenler (${dl.size})", color = MCyan, fontWeight = FontWeight.Bold)
                dl.forEachIndexed { i, t -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { TrackRow(app, t, st.track?.id == t.id, { app.music.playList(dl, i) }, { lib++ }, { listFor = t }) }
                    Text("Sil", color = Color(0xFFFF6B7A), fontSize = 12.sp, modifier = Modifier.clickable { Audius.deleteDownload(app, t); lib++ }.padding(6.dp)) } }
                lists.forEach { (name, l) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("🎶 $name (${l.size})", color = MCyan, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        if (l.isNotEmpty()) Text("▶ Çal", color = Color.White, modifier = Modifier.clickable { app.music.playList(l) }.padding(6.dp))
                        Text("Sil", color = Color(0xFFFF6B7A), modifier = Modifier.clickable { Audius.deleteList(app, name); lib++ }.padding(6.dp))
                    }
                    l.forEachIndexed { i, t -> TrackRow(app, t, st.track?.id == t.id, { app.music.playList(l, i) }, { lib++ }, { listFor = t }) }
                }
            }
        }
    }
    listFor?.let { t ->
        var name by remember(t.id) { mutableStateOf("") }
        androidx.compose.material3.AlertDialog(onDismissRequest = { listFor = null }, containerColor = MCard,
            title = { Text("Çalma listesine ekle", color = Color.White) },
            text = { Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Audius.playlists(app).keys.forEach { n -> Text("🎶 $n", color = Color.White, modifier = Modifier.fillMaxWidth().clickable { Audius.addToList(app, n, t); listFor = null; lib++ }.padding(8.dp)) }
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Yeni liste adı") }, singleLine = true)
            } },
            confirmButton = { androidx.compose.material3.TextButton(onClick = { if (name.isNotBlank()) { Audius.addToList(app, name.trim(), t); lib++ }; listFor = null }) { Text("Ekle", color = MCyan) } })
    }
    var fonTick by remember { mutableIntStateOf(0) }
    Column(Modifier.fillMaxWidth().background(MCard, RoundedCornerShape(18.dp)).border(1.dp, MBlue.copy(alpha = 0.4f), RoundedCornerShape(18.dp)).padding(12.dp)) {
        key(fonTick) {
            ToggleRow("DEDE'nin hikâye fon müziği (Audius)", app.settings.storyMusic) { app.settings.storyMusic = it; if (!it) app.music.stopBackground(); fonTick++ }
            Text("Fon müziği sesi: %${(app.settings.storyMusicVolume * 100).toInt()}", color = TextDim, fontSize = 13.sp)
            Slider(app.settings.storyMusicVolume, { app.settings.storyMusicVolume = it; app.music.backgroundVolume(it); fonTick++ }, valueRange = 0f..0.6f,
                colors = SliderDefaults.colors(thumbColor = MCyan, activeTrackColor = MBlue))
        }
    }
    Hint("Müzikler Audius'un açık müzik ağından gelir ve sanatçıların izin verdiği şekilde çalınır. İndirme yalnızca sanatçının indirmeye izin verdiği parçalarda açıktır; diğerlerini favorilere ekleyebilirsin.")
}

@Composable
private fun MPill(t: String, on: Boolean, onClick: () -> Unit) =
    Text(t, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.background(if (on) MBlue else Color(0xFF0B1E36), RoundedCornerShape(14.dp)).border(1.dp, if (on) MCyan else MBlue.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp))

@Composable
private fun TrackRow(app: com.erhanyaman.sari.SariApp, t: Audius.Track, current: Boolean, onPlay: () -> Unit, onChanged: () -> Unit, onList: () -> Unit) {
    val scope = rememberCoroutineScope()
    var fav by remember(t.id) { mutableStateOf(Audius.isFav(app, t)) }
    var info by remember(t.id) { mutableStateOf("") }
    Column {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(if (current) MBlue.copy(alpha = 0.18f) else Color.Transparent).clickable(enabled = t.streamable, onClick = onPlay).padding(6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            NetImage(app, t.art, Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)))
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(t.title, color = if (t.streamable) Color.White else TextDim, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(t.artist + " · " + "%d:%02d".format(t.duration / 60, t.duration % 60) + if (!t.streamable) " · çalınamaz" else "", color = TextDim, fontSize = 12.sp, maxLines = 1)
            }
            MIcon(if (fav) Icons.Filled.Star else Icons.Outlined.StarBorder, if (fav) Color(0xFFFBBF24) else Color.White) { Audius.toggleFav(app, t); fav = !fav; onChanged() }
            MIcon(Icons.Outlined.LibraryAdd, Color.White, onList)
            if (t.downloadable && !Audius.localFile(app, t).exists()) MIcon(Icons.Outlined.Download, MCyan) { info = "İndiriliyor…"; scope.launch { info = Audius.download(app, t); onChanged() } }
        }
        if (info.isNotBlank()) Text(info, color = MCyan, fontSize = 12.sp, modifier = Modifier.padding(start = 64.dp))
    }
}

@Composable
private fun MIcon(icon: ImageVector, tint: Color, onClick: () -> Unit) =
    Icon(icon, null, tint = tint, modifier = Modifier.size(36.dp).clip(CircleShape).clickable(onClick = onClick).padding(7.dp))

/** Buyuk "simdi calan" karti: kapak, isim, kontrol ve ses. */
@Composable
fun NowPlayingCard(app: com.erhanyaman.sari.SariApp) {
    val st by app.music.state.collectAsState()
    val t = st.track ?: return
    var vol by remember { mutableFloatStateOf(app.music.volume) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(Color(0xFF0B2A55), MCard)))
        .border(1.5.dp, Brush.horizontalGradient(listOf(MBlue, MCyan)), RoundedCornerShape(22.dp)).padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NetImage(app, t.art, Modifier.size(84.dp).clip(RoundedCornerShape(14.dp)))
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(t.title, color = Color.White, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 2)
                Text(t.artist, color = MCyan, fontSize = 13.sp, maxLines = 1)
                Text(if (st.buffering) "Yükleniyor…" else if (st.playing) "▶ Çalıyor · ${st.index + 1}/${st.queue.size}" else "⏸ Duraklatıldı", color = TextDim, fontSize = 12.sp)
            }
        }
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CtrlBtn(Icons.Filled.SkipPrevious) { app.music.prev() }
            CtrlBtn(if (st.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, big = true) { app.music.toggle() }
            CtrlBtn(Icons.Filled.SkipNext) { app.music.next() }
            CtrlBtn(Icons.Outlined.Close) { app.music.stop() }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("🔈", fontSize = 14.sp)
            Slider(vol, { vol = it; app.music.volume = it }, Modifier.weight(1f), colors = SliderDefaults.colors(thumbColor = MCyan, activeTrackColor = MBlue))
            Text("🔊", fontSize = 14.sp)
        }
    }
}

@Composable
private fun CtrlBtn(icon: ImageVector, big: Boolean = false, onClick: () -> Unit) {
    val s = if (big) 56.dp else 44.dp
    Box(Modifier.size(s).background(if (big) Brush.radialGradient(listOf(MCyan, MBlue)) else Brush.radialGradient(listOf(Color(0xFF13325A), MCard)), CircleShape)
        .border(1.2.dp, MCyan.copy(alpha = 0.7f), CircleShape).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(if (big) 30.dp else 22.dp))
    }
}

/** Ana ekrandaki ince muzik cubugu. */
@Composable
fun MiniMusicBar(app: com.erhanyaman.sari.SariApp, nav: Nav) {
    val st by app.music.state.collectAsState()
    val t = st.track ?: return
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp).clip(RoundedCornerShape(18.dp))
        .background(Brush.horizontalGradient(listOf(Color(0xE60B2A55), Color(0xE6071629)))).border(1.dp, MCyan.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
        .clickable { nav.go("page:music") }.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
        NetImage(app, t.art, Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)))
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(t.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(t.artist, color = MCyan, fontSize = 11.sp, maxLines = 1)
        }
        MIcon(Icons.Filled.SkipPrevious, Color.White) { app.music.prev() }
        MIcon(if (st.playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, Color.White) { app.music.toggle() }
        MIcon(Icons.Filled.SkipNext, Color.White) { app.music.next() }
        MIcon(Icons.Outlined.Close, TextDim) { app.music.stop() }
    }
}

/** Internetten kucuk gorsel (kapak, sanatci). */
private val imgCache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(120)
@Composable
fun NetImage(app: com.erhanyaman.sari.SariApp, url: String, modifier: Modifier) {
    var img by remember(url) { mutableStateOf(imgCache.get(url)) }
    LaunchedEffect(url) {
        if (img == null && url.startsWith("http")) img = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                app.http.newCall(okhttp3.Request.Builder().url(url).build()).execute().use { r ->
                    r.body?.bytes()?.let { b -> android.graphics.BitmapFactory.decodeByteArray(b, 0, b.size, android.graphics.BitmapFactory.Options().apply { inSampleSize = 2 }) }
                }?.asImageBitmap()?.also { imgCache.put(url, it) }
            }.getOrNull()
        }
    }
    img?.let { androidx.compose.foundation.Image(it, null, modifier, contentScale = androidx.compose.ui.layout.ContentScale.Crop) }
        ?: Box(modifier.background(Color(0xFF0E2340)), contentAlignment = Alignment.Center) { Icon(Icons.Outlined.MusicNote, null, tint = MCyan.copy(alpha = 0.6f), modifier = Modifier.size(20.dp)) }
}

/** Beyin yedegi: tek dosyaya yedekle / yeni telefonda geri yukle. */
@Composable
fun BackupPage(vm: MainViewModel) {
    val app = vm.app
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        busy = true; scope.launch { msg = runCatching { ctx.contentResolver.openOutputStream(uri)!!.use { Backup.export(app, it) } }.getOrElse { "Yedekleme başarısız: ${it.message}" }; busy = false }
    }
    val load = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        busy = true; scope.launch { msg = runCatching { ctx.contentResolver.openInputStream(uri)!!.use { Backup.import(app, it) } }.getOrElse { "Geri yükleme başarısız: ${it.message}" }; busy = false }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.verticalGradient(listOf(Color(0xFF0B2A55), MCard)))
        .border(1.5.dp, Brush.horizontalGradient(listOf(MBlue, MCyan)), RoundedCornerShape(22.dp)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🧠 Beyin Yedeği", color = Color.White, fontWeight = FontWeight.Black, fontSize = 22.sp)
        Text("Karakterlerin hafızası, sohbet geçmişleri, ayarların, temaların, müzik favorilerin, çalma listelerin, anlatılan hikâyeler ve telefona indirilen müzikler tek bir dosyaya kaydedilir. Telefon değiştirdiğinde bu dosyayı yeni telefonda geri yükle.", color = Color(0xFFDCE8F7), fontSize = 14.sp)
        Text("Güvenlik için yapay zekâ anahtarları, lisans ve cihaz kimliği yedeğe girmez; yeni telefonda yeniden girilir. Yedek dosyası şifrelenmez, kimseyle paylaşma.", color = TextDim, fontSize = 12.sp)
        Text(if (busy) "Çalışıyor…" else "💾 Yedekle", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(MBlue, MCyan)), RoundedCornerShape(14.dp))
            .clickable(enabled = !busy) { save.launch("EROAI-beyin-" + java.text.SimpleDateFormat("yyyyMMdd-HHmm", java.util.Locale.US).format(java.util.Date()) + ".zip") }.padding(12.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Text("📂 Yedekten geri yükle", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth().border(1.5.dp, MCyan, RoundedCornerShape(14.dp))
            .clickable(enabled = !busy) { load.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }.padding(12.dp),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        if (msg.isNotBlank()) Text(msg, color = if (msg.contains("başarısız") || msg.contains("değil")) Color(0xFFFF6B7A) else Color(0xFF6BE38A))
    }
}
