package com.erhanyaman.sari.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.erhanyaman.sari.ai.GeminiClient
import com.erhanyaman.sari.ai.TextAI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipInputStream

/** Ortak sonuc durumu */
private class Job { var busy by mutableStateOf(false); var result by mutableStateOf(""); var error by mutableStateOf(""); var sources by mutableStateOf<List<GeminiClient.Source>>(emptyList()) }

@Composable
private fun Chips(options: List<String>, sel: String, on: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { o ->
            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(if (o == sel) Gold else Color(0xFF1E0F15)).clickable { on(o) }.padding(horizontal = 14.dp, vertical = 8.dp)) {
                Text(o, color = Color.White, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun ResultView(j: Job) {
    val ctx = LocalContext.current
    if (j.busy) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Gold)
    if (j.error.isNotBlank()) Text(j.error, color = Color(0xFFFF8A80))
    if (j.result.isNotBlank()) Column(Modifier.fillMaxWidth().neon(Gold, 16.dp, glow = false).padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SelectionContainer { Text(j.result, color = Color.White, fontSize = 15.sp, lineHeight = 21.sp) }
        j.sources.forEachIndexed { i, s -> Text("${i + 1}. ${s.title}", color = Color(0xFFB9A8FF), fontSize = 12.sp, modifier = Modifier.clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(s.url))) } }) }
        OutlinedButton(onClick = {
            ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("ERHAN AI", j.result))
        }) { Text("Kopyala", color = Gold) }
    }
}

@Composable
fun ToolPage(id: String, vm: MainViewModel, nav: Nav) {
    val titles = mapOf("translate" to "Çeviri", "product" to "Ürün Karşılaştırma", "camera" to "Kamera Analizi", "voicefx" to "Ses Değiştirici",
        "image" to "Görüntü Oluştur", "text" to "Metin Oluştur", "file" to "Dosya Analizi", "research" to "Web Araştırma")
    SubPageScaffold(titles[id] ?: "Araç", { nav.back() }) {
        when (id) {
            "translate" -> TranslateTool(vm)
            "product" -> SearchTool(vm, true)
            "research" -> SearchTool(vm, false)
            "camera" -> CameraTool(vm)
            "voicefx" -> VoiceFxTool(vm)
            "image" -> if (com.erhanyaman.sari.util.FeatureFlags.IMAGE_GENERATION) ImageTool(vm) else Hint("Bu özellik yakında.")
            "text" -> if (com.erhanyaman.sari.util.FeatureFlags.TEXT_CREATION) TextTool(vm) else Hint("Bu özellik yakında.")
            "file" -> if (com.erhanyaman.sari.util.FeatureFlags.FILE_TOOLS) FileTool(vm) else Hint("Bu özellik yakında.")
        }
    }
}

@Composable
private fun TranslateTool(vm: MainViewModel) {
    val j = remember { Job() }
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var lang by remember { mutableStateOf("İngilizce") }
    Panel {
        OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), label = { Text("Çevrilecek metin") }, minLines = 3)
        Chips(listOf("İngilizce", "Türkçe", "Almanca", "Fransızca", "İspanyolca", "Arapça", "Rusça", "İtalyanca"), lang) { lang = it }
        Button(enabled = text.isNotBlank() && !j.busy, onClick = {
            j.busy = true; j.error = ""
            scope.launch {
                try { j.result = vm.app.textAI.chat("Sen profesyonel bir çevirmensin. Verilen metni $lang diline doğal ve doğru biçimde çevir. Yalnızca çeviriyi yaz.", listOf(TextAI.Turn(true, text))).text }
                catch (e: Exception) { j.error = e.message ?: "Hata" }
                j.busy = false
            }
        }) { Text("Çevir") }
    }
    ResultView(j)
}

@Composable
private fun SearchTool(vm: MainViewModel, product: Boolean) {
    val j = remember { Job() }
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("") }
    Panel {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text(if (product) "Ürün / bütçe (ör. 30 bin TL oyun telefonu)" else "Ne araştırayım?") }, minLines = 2)
        Button(enabled = q.isNotBlank() && !j.busy, onClick = {
            j.busy = true; j.error = ""; j.result = ""
            scope.launch {
                try {
                    val date = SimpleDateFormat("d MMMM yyyy HH:mm", Locale("tr")).format(Date())
                    val sys = if (product) "Ürün karşılaştırma uzmanısın. Tarih: $date. Google aramasıyla Türkiye'deki güncel mağaza ve inceleme kaynaklarını tara. Her ürün için: ad, güncel fiyat (kaynağıyla), satıcı, öne çıkan özellikler, artı, eksi, kullanıcı yorumları özeti, alternatifler, sonuç. Fiyat/stok uydurma; sponsorlu içeriği belirt. En fazla 4 ürün."
                        else "İnternet araştırma asistanısın. Tarih: $date. Birden fazla kaynağı incele, Türkçe öz bir özet yaz; güncel bilgi ile genel bilgiyi ayır, kaynakta olmayanı uydurma, çelişkileri belirt."
                    val r = vm.app.gemini.generate(sys, listOf(GeminiClient.Turn("user", q)), useSearch = true, temperature = 0.3)
                    j.result = r.text + if (r.sources.isEmpty()) "\n\n⚠️ Web kaynağı döndürülmedi; bilgiler güncel olmayabilir." else "\n\nAraştırma zamanı: $date"
                    j.sources = r.sources
                } catch (e: Exception) { j.error = (e.message ?: "Hata") + " (Araştırma için Gemini anahtarı gerekir.)" }
                j.busy = false
            }
        }) { Text(if (product) "Karşılaştır" else "Araştır") }
    }
    ResultView(j)
}

@Composable
private fun CameraTool(vm: MainViewModel) {
    val j = remember { Job() }
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf("Nesne / Sahne") }
    var shot by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    val cam = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { b ->
        if (b != null) {
            shot = b; j.busy = true; j.error = ""; j.result = ""
            scope.launch {
                try {
                    val prompt = when (mode) {
                        "Metni Oku" -> "Görseldeki tüm yazıyı olduğu gibi oku ve yaz. Gerekirse sonra kısa özet ekle."
                        "QR / Barkod" -> "Görselde QR kod veya barkod varsa içeriğini oku; okunamıyorsa bunu açıkça söyle, uydurma."
                        else -> "Bu görselde ne olduğunu Türkçe, kısa ve net anlat. Emin olmadığın şeyi belirt."
                    }
                    j.result = vm.app.gemini.generate("Görsel analiz asistanısın.", listOf(GeminiClient.Turn("user", prompt)), imagePng = jpeg(b, 1280), inlineMime = "image/jpeg").text
                } catch (e: Exception) { j.error = e.message ?: "Hata" }
                j.busy = false
            }
        }
    }
    Panel {
        Chips(listOf("Nesne / Sahne", "Metni Oku", "QR / Barkod"), mode) { mode = it }
        Button(onClick = { cam.launch(null) }) { Text("Fotoğraf çek ve analiz et") }
        shot?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))) }
        Hint("Fotoğraf yalnızca bu analiz için Google Gemini'ye gönderilir.")
    }
    ResultView(j)
}

@Composable
private fun VoiceFxTool(vm: MainViewModel) {
    val s = vm.app.settings
    Panel {
        Body("Hazır ayarlar")
        Chips(listOf("Normal", "Daha ince", "Daha kalın", "Hızlı", "Yavaş"), "") { p ->
            when (p) {
                "Normal" -> { s.voicePitchAdj = 1f; s.voiceSpeedAdj = 1f }
                "Daha ince" -> { s.voicePitchAdj = 1.2f; s.voiceSpeedAdj = 1f }
                "Daha kalın" -> { s.voicePitchAdj = 0.82f; s.voiceSpeedAdj = 0.97f }
                "Hızlı" -> { s.voicePitchAdj = 1f; s.voiceSpeedAdj = 1.2f }
                "Yavaş" -> { s.voicePitchAdj = 1f; s.voiceSpeedAdj = 0.85f }
            }
            vm.app.voice.refreshVoiceParams()
        }
        Hint("Konuşma açıkken değişiklik anında duyulur. Karakterin kendi Gemini sesi korunur; yalnızca ton ve hız değişir.")
    }
    VoiceTuning(vm)
    Button(onClick = { vm.app.voice.refreshVoiceParams() }) { Text("Şimdi uygula") }
}

@Composable
private fun ImageTool(vm: MainViewModel) {
    val ctx = LocalContext.current
    val j = remember { Job() }
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var bytes by remember { mutableStateOf<ByteArray?>(null) }
    Panel {
        OutlinedTextField(prompt, { prompt = it }, Modifier.fillMaxWidth(), label = { Text("Ne çizeyim? (ör. neon kırmızı ışıklı gece şehri)") }, minLines = 2)
        Button(enabled = prompt.isNotBlank() && !j.busy, onClick = {
            j.busy = true; j.error = ""; j.result = ""; bytes = null
            scope.launch {
                try {
                    val (img, txt) = vm.app.gemini.generateImage(prompt)
                    bytes = img
                    if (img == null) j.error = "Görsel üretilmedi. ${txt.take(300)}"
                } catch (e: Exception) { j.error = (e.message ?: "Hata") + " (Görsel üretimi ücretsiz Gemini katmanında kapalı olabilir.)" }
                j.busy = false
            }
        }) { Text("Oluştur") }
    }
    ResultView(j)
    bytes?.let { b ->
        val bmp = remember(b) { BitmapFactory.decodeByteArray(b, 0, b.size) }
        if (bmp != null) {
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { j.result = saveToGallery(ctx, b) }) { Text("Galeriye kaydet") }
                OutlinedButton(onClick = { share(ctx, b) }) { Text("Paylaş", color = Gold) }
            }
        }
    }
}

private fun saveToGallery(ctx: Context, b: ByteArray): String {
    if (Build.VERSION.SDK_INT < 29) return "Bu Android sürümünde Paylaş ile kaydedin."
    val v = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, "ERHAN_AI_${System.currentTimeMillis()}.png")
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ERHAN AI")
    }
    val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return "Kaydedilemedi."
    ctx.contentResolver.openOutputStream(uri)?.use { it.write(b) }
    return "Galeriye kaydedildi: Resimler/ERHAN AI"
}

private fun share(ctx: Context, b: ByteArray) {
    val dir = File(ctx.cacheDir, "images").apply { mkdirs() }
    val f = File(dir, "erhan_ai.png").apply { writeBytes(b) }
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Paylaş"))
}

@Composable
private fun TextTool(vm: MainViewModel) {
    val j = remember { Job() }
    val scope = rememberCoroutineScope()
    var kind by remember { mutableStateOf("Rapor") }
    var p by remember { mutableStateOf("") }
    Panel {
        Chips(listOf("Rapor", "E-posta", "Dilekçe", "Sosyal medya", "Özet", "Hikâye"), kind) { kind = it }
        OutlinedTextField(p, { p = it }, Modifier.fillMaxWidth(), label = { Text("Konu ve ayrıntılar") }, minLines = 3)
        Button(enabled = p.isNotBlank() && !j.busy, onClick = {
            j.busy = true; j.error = ""
            scope.launch {
                try { j.result = vm.app.textAI.chat("Profesyonel bir Türkçe içerik yazarısın. İstenen türde ($kind), açık, düzgün ve kullanıma hazır bir metin yaz. Bilmediğin kişisel bilgileri [köşeli parantez] ile yer tutucu bırak.", listOf(TextAI.Turn(true, p))).text }
                catch (e: Exception) { j.error = e.message ?: "Hata" }
                j.busy = false
            }
        }) { Text("Oluştur") }
    }
    ResultView(j)
}

@Composable
private fun FileTool(vm: MainViewModel) {
    val ctx = LocalContext.current
    val j = remember { Job() }
    val scope = rememberCoroutineScope()
    var q by remember { mutableStateOf("Bu dosyayı özetle ve önemli noktaları çıkar.") }
    var name by remember { mutableStateOf("") }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        name = uri.lastPathSegment ?: "dosya"
        j.busy = true; j.error = ""; j.result = ""
        scope.launch {
            try { j.result = analyzeFile(ctx, vm, uri, q) } catch (e: Exception) { j.error = e.message ?: "Hata" }
            j.busy = false
        }
    }
    Panel {
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text("Dosya hakkında ne yapayım?") }, minLines = 2)
        Button(enabled = !j.busy, onClick = { pick.launch("*/*") }) { Text("Dosya seç ve analiz et") }
        if (name.isNotBlank()) Hint("Dosya: $name")
        Hint("PDF, görsel ve metin dosyaları Gemini ile; Word (.docx), Excel (.xlsx) ve PowerPoint (.pptx) dosyalarının metni çıkarılarak bağlı yapay zekâyla incelenir. Eski .doc/.xls biçimi desteklenmez.")
    }
    ResultView(j)
}

suspend fun analyzeFile(ctx: Context, vm: MainViewModel, uri: Uri, q: String): String {
    val mime = ctx.contentResolver.getType(uri).orEmpty()
    val bytes = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() } } ?: throw Exception("Dosya okunamadı.")
    if (bytes.size > 18_000_000) throw Exception("Dosya çok büyük (en fazla ~18 MB).")
    val sys = "Belge analiz asistanısın. Türkçe, düzenli ve doğru cevap ver; belgede olmayan bilgiyi uydurma."
    if (mime == "application/pdf" || mime.startsWith("image/")) {
        return vm.app.gemini.generate(sys, listOf(GeminiClient.Turn("user", q)), imagePng = bytes, inlineMime = mime, temperature = 0.3).text
    }
    val text = when {
        mime.contains("wordprocessingml") -> officeText(bytes, Regex("word/document\\.xml"))
        mime.contains("spreadsheetml") -> officeText(bytes, Regex("xl/sharedStrings\\.xml|xl/worksheets/sheet\\d+\\.xml"))
        mime.contains("presentationml") -> officeText(bytes, Regex("ppt/slides/slide\\d+\\.xml"))
        mime.startsWith("text/") || mime.contains("json") || mime.contains("csv") || mime.contains("xml") -> String(bytes, Charsets.UTF_8)
        else -> throw Exception("Bu dosya türü desteklenmiyor ($mime).")
    }.take(60_000)
    if (text.isBlank()) throw Exception("Dosyadan metin çıkarılamadı.")
    return vm.app.textAI.chat(sys, listOf(TextAI.Turn(true, "$q\n\n--- Belge içeriği ---\n$text"))).text
}

/** Office Open XML (docx/xlsx/pptx) icinden duz metin. */
private fun officeText(bytes: ByteArray, entries: Regex): String {
    val sb = StringBuilder()
    ZipInputStream(bytes.inputStream()).use { z ->
        var e = z.nextEntry
        while (e != null) {
            if (entries.matches(e.name)) {
                val xml = z.readBytes().toString(Charsets.UTF_8)
                sb.append(xml.replace(Regex("</w:p>|</a:p>|</row>|<br/>"), "\n").replace(Regex("<[^>]+>"), " ")
                    .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace(Regex("[ \\t]+"), " ")).append("\n")
            }
            e = z.nextEntry
        }
    }
    return sb.toString().trim()
}
