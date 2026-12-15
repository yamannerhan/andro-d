package com.erhanyaman.sari.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.erhanyaman.sari.automation.Automations
import com.erhanyaman.sari.memory.Automation
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val df = SimpleDateFormat("d MMM HH:mm", Locale("tr"))
private fun num(s: String) = s.replace(',', '.').toDoubleOrNull()

@Composable
fun WeightPage(vm: MainViewModel) {
    val t = vm.app.trackers
    val st by t.state.collectAsState()
    var kg by remember { mutableStateOf("") }
    var start by remember { mutableStateOf(if (st.startKg > 0) fmt(st.startKg) else "") }
    var target by remember { mutableStateOf(if (st.targetKg > 0) fmt(st.targetKg) else "") }
    Panel {
        Body("Mevcut: ${if (st.currentKg > 0) fmt(st.currentKg) + " kg" else "—"} · Hedef: ${if (st.targetKg > 0) fmt(st.targetKg) + " kg" else "—"}")
        androidx.compose.material3.LinearProgressIndicator({ st.progress }, Modifier.fillMaxWidth(), color = Gold)
        Hint("Hedef ilerleme: %${(st.progress * 100).toInt()}")
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(kg, { kg = it }, Modifier.weight(1f), label = { Text("Bugünkü kilo (kg)") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            Spacer(Modifier.width(8.dp))
            Button(enabled = num(kg) != null, onClick = { num(kg)?.let { t.addWeight(it) }; kg = "" }) { Text("Ekle") }
        }
    }
    SectionLabel("Hedeflerim")
    Panel {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(start, { start = it }, Modifier.weight(1f), label = { Text("Başlangıç kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            OutlinedTextField(target, { target = it }, Modifier.weight(1f), label = { Text("Hedef kg") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
        Button(enabled = num(start) != null && num(target) != null, onClick = { t.setGoal(num(start)!!, num(target)!!) }) { Text("Hedefi kaydet") }
    }
    SectionLabel("Kayıtlar")
    st.weights.sortedByDescending { it.time }.take(60).forEach { Hint("${df.format(Date(it.time))} — ${fmt(it.kg)} kg") }
}

@Composable
fun WaterPage(vm: MainViewModel) {
    val t = vm.app.trackers
    val st by t.state.collectAsState()
    val today = st.waterToday()
    Panel {
        Text("$today / ${st.waterGoal}", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.Black)
        Hint("bardak (≈250 ml) bugün")
        androidx.compose.material3.LinearProgressIndicator({ (today.toFloat() / st.waterGoal).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(8.dp), color = Color(0xFF38BDF8))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = { t.water(1) }) { Text("+1 bardak") }
            Button(onClick = { t.water(-1) }) { Text("−1") }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Body("Günlük hedef: ${st.waterGoal}")
            Spacer(Modifier.weight(1f))
            Button(onClick = { t.setWaterGoal(st.waterGoal - 1) }) { Text("−") }
            Spacer(Modifier.width(6.dp))
            Button(onClick = { t.setWaterGoal(st.waterGoal + 1) }) { Text("+") }
        }
    }
    Hint("Hatırlatma istersen Hatırlatıcı ve Otomasyon'dan \"Günlük hatırlatma\" ekleyebilir ya da sesli olarak \"her 2 saatte su içmeyi hatırlat\" diyebilirsin.")
}

@Composable
fun WorkoutPage(vm: MainViewModel) {
    val t = vm.app.trackers
    val st by t.state.collectAsState()
    var name by remember { mutableStateOf("") }
    var detail by remember { mutableStateOf("") }
    Panel {
        Body("Spor serisi: ${st.streak()} gün")
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("Egzersiz (ör. Bench press, Koşu)") }, singleLine = true)
        OutlinedTextField(detail, { detail = it }, Modifier.fillMaxWidth(), label = { Text("Ağırlık / Set / Tekrar / Süre (ör. 60 kg 4x10)") }, singleLine = true)
        Button(enabled = name.isNotBlank(), onClick = { t.addWorkout(name.trim(), detail.trim()); name = ""; detail = "" }) { Text("Kaydet") }
    }
    st.workouts.sortedByDescending { it.time }.take(100).forEach { w ->
        Column(Modifier.fillMaxWidth().neon(Gold, 12.dp, glow = false).padding(10.dp)) {
            Text(w.name, color = Color.White, fontWeight = FontWeight.Bold)
            Hint("${df.format(Date(w.time))} · ${w.detail}")
        }
    }
}

@Composable
fun MedsPage(vm: MainViewModel) {
    val app = vm.app
    val st by app.trackers.state.collectAsState()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var times by remember { mutableStateOf("08:00") }
    var note by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    Panel {
        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("İlaç / takviye adı") }, singleLine = true)
        OutlinedTextField(times, { times = it }, Modifier.fillMaxWidth(), label = { Text("Saatler (ör. 08:00, 20:00)") }, singleLine = true)
        OutlinedTextField(note, { note = it }, Modifier.fillMaxWidth(), label = { Text("Not (ör. tok karnına)") }, singleLine = true)
        if (err.isNotBlank()) Text(err, color = Color(0xFFFF8A80))
        Button(enabled = name.isNotBlank(), onClick = {
            val parsed = times.split(',', ' ', ';').filter { it.isNotBlank() }.map { it.trim().split(':', '.') }
                .mapNotNull { p -> val h = p.getOrNull(0)?.toIntOrNull(); val m = p.getOrNull(1)?.toIntOrNull() ?: 0; if (h != null && h in 0..23 && m in 0..59) h to m else null }
            if (parsed.isEmpty()) { err = "Saatleri 08:00 biçiminde yaz."; return@Button }
            err = ""
            val nm = name.trim()
            app.trackers.addMedicine(nm, parsed.joinToString(", ") { "%02d:%02d".format(it.first, it.second) }, note.trim())
            scope.launch {
                parsed.forEach { (h, m) ->
                    val a = Automation(type = "daily_reminder", label = "İlaç: $nm" + if (note.isNotBlank()) " (${note.trim()})" else "", param = "ilac:$nm", hour = h, minute = m)
                    val id = app.db.dao().insertAutomation(a)
                    Automations.schedule(app, a.copy(id = id))
                }
                name = ""; note = ""
            }
        }) { Text("Ekle ve hatırlat") }
        Hint("Her saat için günlük bildirim kurulur. Doz değişikliği için doktoruna danış.")
    }
    st.medicines.forEach { m ->
        Row(Modifier.fillMaxWidth().neon(Gold, 12.dp, glow = false).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.name, color = Color.White, fontWeight = FontWeight.Bold)
                Hint("${m.times}${if (m.note.isNotBlank()) " · " + m.note else ""}")
            }
            Icon(Icons.Filled.Delete, "Sil", tint = Color(0xFFFF8A80), modifier = Modifier.clickable {
                app.trackers.removeMedicine(m.id)
                scope.launch {
                    app.db.dao().automations().filter { it.param == "ilac:${m.name}" }.forEach { Automations.cancel(app, it.id); app.db.dao().deleteAutomation(it) }
                }
            })
        }
    }
}

@Composable
fun NotesPage(vm: MainViewModel, kind: String) {
    val t = vm.app.trackers
    val st by t.state.collectAsState()
    var text by remember { mutableStateOf("") }
    Panel {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text(if (kind == "hastalik") "Hastalık / belirti / tarih (ör. Grip, 3 gün ateş)" else "Tahlil, rapor veya doktor notu") }, minLines = 3)
        Button(enabled = text.isNotBlank(), onClick = { t.addNote(kind, text.trim()); text = "" }) { Text("Kaydet") }
        Hint("Notlar yalnızca bu telefonda saklanır.")
    }
    st.notes.filter { it.kind == kind }.sortedByDescending { it.time }.forEach { n ->
        Row(Modifier.fillMaxWidth().neon(Gold, 12.dp, glow = false).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(df.format(Date(n.time)), color = Gold, fontSize = 12.sp)
                Text(n.text, color = Color.White)
            }
            Icon(Icons.Filled.Delete, "Sil", tint = Color(0xFFFF8A80), modifier = Modifier.clickable { t.removeNote(n.id) })
        }
    }
}

@Composable
fun FirstAidPage() {
    Column(Modifier.fillMaxWidth().background(Color(0xFF3A0A12), RoundedCornerShape(16.dp)).border(1.5.dp, Color(0xFFFF2D55), RoundedCornerShape(16.dp)).padding(14.dp)) {
        Text("ACİL: 112", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Black)
        Text("Zehirlenme danışma: 114 (Ulusal Zehir Danışma Merkezi)", color = Color.White)
    }
    listOf(
        "Bilinç yok, nefes almıyor" to "112'yi ara (hoparlöre al). Göğsün ortasına iki elle, dakikada 100–120 hızla, yaklaşık 5–6 cm derinlikte kesintisiz bas. Eğitimliysen 30 bası / 2 nefes. Yakında otomatik şok cihazı (OED) varsa getirt ve sesli talimatlarına uy.",
        "Ciddi kanama" to "Temiz bir bez veya gazlı bezle yaranın üstüne doğrudan ve sürekli bastır; kan geçerse üstüne ekle, kaldırma. 112'yi ara.",
        "Boğulma (öksüremiyor, konuşamıyor)" to "Yetişkinde: öne eğ, kürek kemiklerinin arasına 5 sırt vuruşu, ardından 5 karın baskısı (Heimlich). Cisim çıkana kadar sırayla tekrarla. Bilinci kaybolursa 112 ve kalp masajı.",
        "Yanık" to "Yanık bölgeyi en az 20 dakika serin akan suyla soğut. Buz, yoğurt, diş macunu sürme; su toplamışsa patlatma. Yüz, el, eklem, genital bölge ya da geniş yanıklarda 112.",
        "İnme (felç) şüphesi" to "Yüzde kayma, kolda güçsüzlük, konuşma bozukluğu: hemen 112. Belirtilerin başladığı saati not et. Yiyecek/içecek verme.",
        "Kalp krizi şüphesi" to "Göğüste baskı/ağrı, kola, çeneye, sırta yayılan ağrı, terleme, nefes darlığı: hemen 112. Kişiyi dinlendir, yürütme.",
        "Nöbet (kasılma)" to "Etrafındaki sert cisimleri uzaklaştır, başının altına yumuşak bir şey koy, ağzına hiçbir şey sokma, tutmaya çalışma. Süreyi ölç; 5 dakikayı geçerse ya da ilk kez oluyorsa 112. Bitince yan yatır.",
        "Kırık / burkulma" to "Hareket ettirme, bulunduğu pozisyonda sabitle. Açık yarada kanamayı durdur. Boyun/sırt yaralanması şüphesinde kişiyi kımıldatma, 112.",
        "Zehirlenme" to "Kusturmaya çalışma. Ürünün kutusunu yanına al ve 114'ü ara; bilinç bulanıklığı veya nefes sorunu varsa 112.",
    ).forEach { (t, d) ->
        Column(Modifier.fillMaxWidth().neon(Gold, 14.dp, glow = false).padding(12.dp)) {
            Text(t, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(d, color = Color(0xFFDAD2D6), fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
    Hint("Bu bilgiler genel rehberdir ve ilk yardım eğitiminin ya da sağlık profesyonelinin yerini tutmaz.")
}

@Composable
fun ChartPage(vm: MainViewModel) {
    val st by vm.app.trackers.state.collectAsState()
    val pts = st.weights.sortedBy { it.time }.takeLast(60)
    Panel {
        Body("Kilo değişimi")
        if (pts.size < 2) Hint("Grafik için en az iki kilo kaydı gerekli. Kilo Takibi'nden ekleyebilirsin.")
        else {
            val min = (pts.minOf { it.kg }.coerceAtMost(if (st.targetKg > 0) st.targetKg else Double.MAX_VALUE)) - 1
            val max = pts.maxOf { it.kg } + 1
            val accent = Gold
            Canvas(Modifier.fillMaxWidth().height(220.dp)) {
                fun y(v: Double) = (size.height * (1 - (v - min) / (max - min))).toFloat()
                for (k in 0..4) drawLine(Color(0x33FFFFFF), Offset(0f, size.height * k / 4), Offset(size.width, size.height * k / 4))
                if (st.targetKg > 0) drawLine(Color(0xFF22C55E), Offset(0f, y(st.targetKg)), Offset(size.width, y(st.targetKg)), strokeWidth = 3f)
                val path = Path()
                pts.forEachIndexed { i, p ->
                    val x = size.width * i / (pts.size - 1)
                    if (i == 0) path.moveTo(x, y(p.kg)) else path.lineTo(x, y(p.kg))
                }
                drawPath(path, accent, style = Stroke(5f))
                pts.forEachIndexed { i, p -> drawCircle(Color.White, 5f, Offset(size.width * i / (pts.size - 1), y(p.kg))) }
            }
            Hint("İlk: ${fmt(pts.first().kg)} kg · Son: ${fmt(pts.last().kg)} kg${if (st.targetKg > 0) " · Hedef (yeşil): ${fmt(st.targetKg)} kg" else ""}")
        }
    }
}
