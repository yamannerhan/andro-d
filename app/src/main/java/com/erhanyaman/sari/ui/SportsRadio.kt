package com.erhanyaman.sari.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.data.Matches
import com.erhanyaman.sari.data.Weather
import com.erhanyaman.sari.live.Radio
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val Up = Color(0xFFFF4D5E)
private val Down = Color(0xFF38BDF8)
private val Live = Color(0xFF22E36B)

/** Ana ekrandaki mini kayan serit: hava durumu, favori maclar, calan radyo; 5 sn'de bir sirayla. Gol olunca o mac hemen gosterilir. */
@Composable
fun HomeTicker(vm: MainViewModel, nav: Nav, neon: Color) {
    val app = vm.app
    val wx by Weather.latest.collectAsState()
    val favs by Matches.favMatches.collectAsState()
    val goal by Matches.lastGoal.collectAsState()
    val radio by app.radio.state.collectAsState()
    LaunchedEffect(Unit) {
        while (true) {
            if (System.currentTimeMillis() - Weather.latestAt > 30 * 60_000L) runCatching { Weather.fetch(app) }
            delay(5 * 60_000L)
        }
    }
    val items = buildList<Pair<String, Any>> {
        add("wx" to (wx ?: Unit))
        favs.forEach { add(it.key to it) }
        if (radio.station != null && (radio.playing || radio.buffering)) add("radio" to radio.station!!)
    }
    var index by remember { mutableIntStateOf(0) }
    var manual by remember { mutableLongStateOf(0L) }
    val freshGoal = goal?.takeIf { System.currentTimeMillis() - it.at < 20_000 }
    LaunchedEffect(items.size) { while (true) { delay(5000); if (System.currentTimeMillis() - manual > 8000) index = (index + 1) % items.size.coerceAtLeast(1) } }
    LaunchedEffect(goal) { goal?.let { g -> items.indexOfFirst { it.first == g.match.key }.takeIf { it >= 0 }?.let { index = it; manual = System.currentTimeMillis() + 12_000 } } }
    val cur = items.getOrNull(index % items.size.coerceAtLeast(1)) ?: items.first()

    Row(Modifier.height(34.dp), verticalAlignment = Alignment.CenterVertically) {
        if (items.size > 1) Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Önceki", tint = neon,
            modifier = Modifier.size(22.dp).clip(CircleShape).clickable { index = (index - 1 + items.size) % items.size; manual = System.currentTimeMillis() })
        AnimatedContent(cur, transitionSpec = {
            (slideInVertically { it } + fadeIn()) togetherWith (slideOutVertically { -it } + fadeOut())
        }, label = "ticker", contentKey = { it.first + "#" + (it.second as? Matches.Match)?.score }, modifier = Modifier.padding(horizontal = 4.dp)) { item ->
            val v = item.second
            Row(Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                when (v) { is Matches.Match -> nav.go("page:matches"); is Radio.Station -> nav.go("page:radio"); else -> nav.go("page:weather") }
            }.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                when (v) {
                    is Weather.Report -> {
                        Text(Weather.emoji(v.now.code), fontSize = 18.sp)
                        Spacer(Modifier.width(6.dp))
                        Text(v.place.substringBefore(','), color = Color.White, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 120.dp))
                        Text("  ${v.now.temp.roundToInt()}°C", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        v.days.firstOrNull()?.let { d ->
                            Text("  ↑${d.max.roundToInt()}°", color = Up, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(" ↓${d.min.roundToInt()}°", color = Down, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        if (v.alerts.isNotEmpty()) Text("  ⚠️", fontSize = 14.sp)
                    }
                    is Matches.Match -> MatchTickerRow(v, freshGoal?.match?.key == v.key)
                    is Radio.Station -> {
                        Text("📻", fontSize = 16.sp); Spacer(Modifier.width(6.dp))
                        Text("ERO FM · ${v.name}", color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 220.dp))
                    }
                    else -> Text("⛅ Hava durumu yükleniyor…", color = Color.White, fontSize = 14.sp)
                }
            }
        }
        if (items.size > 1) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Sonraki", tint = neon,
            modifier = Modifier.size(22.dp).clip(CircleShape).clickable { index = (index + 1) % items.size; manual = System.currentTimeMillis() })
    }
}

@Composable
private fun MatchTickerRow(m: Matches.Match, goal: Boolean) {
    val inf = rememberInfiniteTransition(label = "g")
    val blink by inf.animateFloat(0.35f, 1f, infiniteRepeatable(tween(450), RepeatMode.Reverse), label = "b")
    if (goal) Text("⚽ GOL! ", color = Color(0xFFFFD600), fontWeight = FontWeight.Black, fontSize = 15.sp, modifier = Modifier.alpha(blink))
    else Text("⚽ ", fontSize = 14.sp)
    Text(short(m.home), color = Color.White, fontSize = 14.sp, maxLines = 1)
    Text(if (m.state == "pre") "  -  " else "  ${m.hs} - ${m.aws}  ", color = if (goal) Color(0xFFFFD600) else Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp)
    Text(short(m.away), color = Color.White, fontSize = 14.sp, maxLines = 1)
    Text("  " + m.statusText(), color = if (m.live) Live else Color(0xFFB9C2CF), fontSize = 12.sp, fontWeight = FontWeight.Bold,
        modifier = if (m.live) Modifier.alpha(blink) else Modifier)
}

private fun short(n: String) = if (n.length > 12) n.take(11) + "." else n

/** Mac sonuclari: lig secimi, gun secimi, canli skorlar, yildizla favori. */
@Composable
fun MatchesPage(vm: MainViewModel) {
    val app = vm.app
    val scope = rememberCoroutineScope()
    var league by remember { mutableStateOf(Matches.LEAGUES[0].id) }
    var dayOff by remember { mutableIntStateOf(0) }
    var list by remember { mutableStateOf<List<Matches.Match>?>(null) }
    var err by remember { mutableStateOf(false) }
    var favTick by remember { mutableIntStateOf(0) }
    val favs by Matches.favMatches.collectAsState()
    LaunchedEffect(league, dayOff) {
        list = null; err = false
        while (true) {
            val r = Matches.fetch(app, league, Matches.dayKey(dayOff))
            if (r == null) err = true else { list = r; err = false }
            delay(if (r?.any { it.live } == true) 20_000L else 120_000L)
        }
    }
    if (favs.isNotEmpty()) Panel {
        Body("⭐ Favori maçların (ana ekranda döner)")
        favs.forEach { m -> MatchRow(m, true) { Matches.toggleFav(app, m); favTick++ } }
        Hint("Favori maçta gol olunca gol sesi çalar, bildirim gelir ve asistan sesle söyler.")
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Matches.LEAGUES.forEach { l ->
            val on = l.id == league
            Text(l.name, color = if (on) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.background(if (on) Gold else Color(0xFF14202E), RoundedCornerShape(12.dp)).clickable { league = l.id }.padding(horizontal = 12.dp, vertical = 8.dp))
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(-1 to "Dün", 0 to "Bugün", 1 to "Yarın").forEach { (o, t) ->
            Text(t, color = if (o == dayOff) Color.Black else Color.White, fontSize = 13.sp,
                modifier = Modifier.background(if (o == dayOff) Gold else Color(0xFF14202E), RoundedCornerShape(12.dp)).clickable { dayOff = o }.padding(horizontal = 14.dp, vertical = 7.dp))
        }
    }
    val l = list
    when {
        l == null && err -> Hint("Skor servisine ulaşılamadı. İnternet bağlantını kontrol et.")
        l == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Gold) }
        l.isEmpty() -> Hint("${Matches.leagueName(league)} için bu gün maç yok.")
        else -> Panel {
            key(favTick, favs) { l.sortedWith(compareBy({ it.state != "in" }, { it.timeMs })).forEach { m -> MatchRow(m, Matches.isFav(app, m)) { Matches.toggleFav(app, m); favTick++ } } }
        }
    }
    var keyText by remember { mutableStateOf("") }
    val remaining by Matches.afRemaining.collectAsState()
    var hasKey by remember { mutableStateOf(Matches.afKey(app) != null) }
    Panel {
        Body("⚙ Veri kaynağı")
        if (hasKey) {
            Hint("API-Football bağlı ✓" + if (remaining >= 0) " · bugün kalan istek: $remaining / 100" else "")
            Hint("Ücretsiz planda günde 100 istek var; bitince skorlar otomatik olarak yedek kaynaktan (ESPN) gelir.")
            OutlineButton("Anahtarı kaldır") { app.secure.delete("apifootball_key"); hasKey = false }
        } else {
            Hint("Şu an yedek kaynak (ESPN) kullanılıyor. Daha ayrıntılı skor ve gol bilgisi için dashboard.api-football.com adresinden ücretsiz API-Football anahtarı alıp buraya yapıştır. Anahtar bu telefonda şifreli saklanır.")
            OutlinedTextField(keyText, { keyText = it.trim() }, label = { Text("API-Football anahtarı") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (keyText.length >= 20) OutlineButton("Kaydet") { app.secure.put("apifootball_key", keyText); keyText = ""; hasKey = true }
        }
    }
    Hint("Yıldıza dokunarak maçı favorile. Canlı favori maçlar sık aralıklarla yenilenir; gol olunca haber verilir.")
}

@Composable
private fun MatchRow(m: Matches.Match, fav: Boolean, onStar: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(m.statusText(), color = if (m.live) Live else TextDim, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(46.dp))
        Column(Modifier.weight(1f)) {
            Row { Text(m.home, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1); if (m.state != "pre") Text("${m.hs}", color = Color.White, fontWeight = FontWeight.Black) }
            Row { Text(m.away, color = Color.White, modifier = Modifier.weight(1f), maxLines = 1); if (m.state != "pre") Text("${m.aws}", color = Color.White, fontWeight = FontWeight.Black) }
            if (m.goals.isNotEmpty()) Text(m.goals.joinToString("  ") { "⚽ ${it.minute} ${it.scorer}" }, color = TextDim, fontSize = 11.sp, maxLines = 2)
        }
        Icon(if (fav) Icons.Filled.Star else Icons.Outlined.StarBorder, "Favori", tint = if (fav) Color(0xFFFBBF24) else Color.White,
            modifier = Modifier.padding(start = 8.dp).size(30.dp).clip(CircleShape).clickable(onClick = onStar).padding(3.dp))
    }
}

/** ERO FM: ruh haline gore kanal, tur, arama, ses ve kontrol. */
@Composable
fun RadioPage(vm: MainViewModel) {
    val app = vm.app
    val st by app.radio.state.collectAsState()
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().neon(Color(0xFF2F6BFF), 20.dp).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Portrait(com.erhanyaman.sari.live.ChipDefaults.FM, Modifier.size(110.dp).border(2.dp, Color(0xFF2F6BFF), CircleShape))
        Text(st.station?.name ?: "ERO FM", color = Color.White, fontWeight = FontWeight.Black, fontSize = 20.sp, maxLines = 2)
        Text(when {
            st.error.isNotBlank() -> st.error
            st.buffering -> "Bağlanıyor…"
            st.playing -> "▶ Yayında" + if (st.label.isNotBlank()) " · ${st.label}" else ""
            st.station != null -> "Duraklatıldı"
            else -> "Ruh haline göre bir kanal seç ya da \"ERO FM, oynak bir şey aç\" de."
        }, color = if (st.error.isNotBlank()) Up else TextDim, fontSize = 14.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (st.station != null) {
                RadioBtn(if (st.playing) "⏸ Durdur" else "▶ Devam") { if (st.playing) app.radio.pause() else app.radio.resume() }
                RadioBtn("⏭ Sonraki") { app.radio.next() }
                RadioBtn("⏹ Kapat") { app.radio.stop() }
            }
        }
        if (st.station != null) Row(verticalAlignment = Alignment.CenterVertically) {
            RadioBtn("🔉") { app.radio.volume("ses_kis", null) }
            Spacer(Modifier.width(10.dp))
            RadioBtn("🔊") { app.radio.volume("ses_ac", null) }
        }
    }
    Panel {
        Body("Ruh haline göre")
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Radio.MOODS.forEach { m ->
                Text(m.first, color = Color.White, fontSize = 13.sp, modifier = Modifier.background(Color(0xFF14202E), RoundedCornerShape(12.dp))
                    .border(1.dp, Color(0xFF2F6BFF), RoundedCornerShape(12.dp)).clickable { scope.launch { app.radio.find(m.second.first()) } }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        OutlinedTextField(q, { q = it }, label = { Text("Kanal ara (örn. Kral Pop, TRT FM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (q.isNotBlank()) OutlineButton("Ara ve çal") { scope.launch { app.radio.find(q) } }
    }
    var all by remember { mutableStateOf<List<Radio.Station>>(emptyList()) }
    var filter by remember { mutableStateOf("") }
    LaunchedEffect(Unit) { all = app.radio.allTurkey() }
    Panel {
        Body("📻 Tüm radyolar (${all.size})")
        OutlinedTextField(filter, { filter = it }, label = { Text("Listede ara: CNN Türk, Power, TRT…") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        val shown = remember(all, filter) { (if (filter.isBlank()) all else all.filter { Radio.matches(it, filter) }).take(80) }
        if (all.isEmpty()) Hint("Liste yükleniyor…")
        shown.forEach { s ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { app.radio.play(s) }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (s.id == st.station?.id) "🔊" else "📻", fontSize = 15.sp); Spacer(Modifier.width(8.dp))
                Text(s.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            }
        }
    }
    if (st.list.isNotEmpty()) Panel {
        Body("Kanallar")
        st.list.forEachIndexed { i, s ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { app.radio.play(s) }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (s.id == st.station?.id) "🔊" else "📻", fontSize = 16.sp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (s.tags.isNotBlank()) Text(s.tags.take(60), color = TextDim, fontSize = 11.sp, maxLines = 1)
                }
                if (s.bitrate > 0) Text("${s.bitrate} kbps", color = TextDim, fontSize = 11.sp)
            }
        }
    }
    Hint("Kanallar, herkese açık ücretsiz radyo dizini Radio Browser'dan bulunur ve uygulamanın içinde çalar. Kanal açılırken ve değişirken ERO FM açılış sesi çalar.")
}

@Composable
private fun RadioBtn(t: String, onClick: () -> Unit) =
    Text(t, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.background(Color(0xFF13233D), RoundedCornerShape(14.dp))
        .border(1.dp, Color(0xFF2F6BFF), RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 9.dp))

/** ERO FM ana ekran kontrolleri: oynat/durdur, kanal degistir, ses kis/ac, kapat; anlik kanal adi. */
@Composable
fun FmControls(vm: MainViewModel, nav: Nav, neon: Color) {
    val app = vm.app
    val st by app.radio.state.collectAsState()
    val scope = rememberCoroutineScope()
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = 6.dp)) {
        Text(when {
            st.buffering -> "📡 Bağlanıyor…"
            st.station != null -> (if (st.playing) "🔴 CANLI · " else "⏸ ") + st.station!!.name
            else -> "Radyo • Müzik • Haber • Spor"
        }, color = Color.White, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 300.dp).clickable { nav.go("page:radio") })
        Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            FmKey("🔉", neon) { app.radio.volume("ses_kis", null) }
            FmKey(if (st.playing) "⏸" else "▶", neon, big = true) {
                when {
                    st.playing -> app.radio.pause()
                    st.station != null -> app.radio.resume()
                    else -> scope.launch { app.radio.find("") }
                }
            }
            FmKey("⏭", neon) { if (st.list.isEmpty()) scope.launch { app.radio.find("") } else app.radio.next() }
            FmKey("🔊", neon) { app.radio.volume("ses_ac", null) }
            if (st.station != null) FmKey("⏹", neon) { app.radio.stop() }
        }
    }
}

@Composable
private fun FmKey(t: String, neon: Color, big: Boolean = false, onClick: () -> Unit) {
    val s = if (big) 52.dp else 42.dp
    Box(Modifier.size(s).background(Brush2.fm, CircleShape).border(1.6.dp, if (big) Color(0xFFFF2D55) else neon, CircleShape).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center) { Text(t, fontSize = if (big) 22.sp else 17.sp, color = Color.White) }
}

private object Brush2 { val fm = androidx.compose.ui.graphics.Brush.radialGradient(listOf(Color(0xFF13233D), Color(0xFF040A14))) }

/** ERO FM portresinin etrafinda calan radyoya gore atan kirmizi-mavi halkalar. */
@Composable
fun FmRings(app: com.erhanyaman.sari.SariApp, modifier: Modifier) {
    val st by app.radio.state.collectAsState()
    val inf = rememberInfiniteTransition(label = "fm")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1600)), label = "t")
    if (!st.playing) return
    androidx.compose.foundation.Canvas(modifier) {
        for (i in 0 until 3) {
            val f = (t + i / 3f) % 1f
            drawCircle((if (i % 2 == 0) Color(0xFF2F6BFF) else Color(0xFFFF2D55)).copy(alpha = (1f - f) * 0.6f), size.minDimension / 2f * (1f + 0.35f * f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(4f))
        }
    }
}
