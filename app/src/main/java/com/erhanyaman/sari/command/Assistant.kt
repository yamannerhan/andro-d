package com.erhanyaman.sari.command

import android.content.Intent
import android.net.Uri
import com.erhanyaman.sari.SariApp
import com.erhanyaman.sari.ai.GeminiClient
import com.erhanyaman.sari.apps.AppRepository
import com.erhanyaman.sari.automation.Automations
import com.erhanyaman.sari.memory.AppAlias
import com.erhanyaman.sari.memory.Automation
import com.erhanyaman.sari.memory.ChatMessage
import com.erhanyaman.sari.memory.GroupAlias
import com.erhanyaman.sari.memory.MemoryNote
import com.erhanyaman.sari.messaging.Messaging
import com.erhanyaman.sari.vision.ScreenCapture
import com.erhanyaman.sari.vision.SariAccessibilityService
import com.erhanyaman.sari.util.Notifier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Yetki seviyeleri (Trusted Security System). */
enum class Level(val title: String) {
    FREE("Seviye 1 – Serbest"),
    CONFIRM("Seviye 2 – Onaylı"),
    HIGH("Seviye 3 – Yüksek güvenlik"),
}

data class PendingAction(
    val level: Level,
    val title: String,
    val details: List<Pair<String, String>>,
    val spoken: String,
    val run: suspend () -> String,
)

data class ChoiceRequest(val question: String, val options: List<String>, val onPick: suspend (Int) -> Unit)

/**
 * Komut motoru: ses/metin -> niyet -> dogrulama -> izin/lisans kontrolu -> (gerekirse) onay -> islem -> sonuc.
 * Gemini yalnizca niyet ONERIR; hicbir islem Gemini cevabiyla dogrudan calismaz.
 */
class Assistant(private val app: SariApp) {
    private val dao = app.db.dao()
    private val _pending = MutableStateFlow<PendingAction?>(null)
    val pending: StateFlow<PendingAction?> = _pending
    private val _choice = MutableStateFlow<ChoiceRequest?>(null)
    val choice: StateFlow<ChoiceRequest?> = _choice
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private var followUp: (suspend (String) -> Unit)? = null
    private var lastFromVoice = false

    /** MainActivity tarafindan ayarlanir: SARI'yi arka plana alip onceki uygulamaya donmek icin. */
    var moveToBack: (() -> Unit)? = null

    init {
        app.voice.onSpeechDone = {
            if (app.settings.conversationMode && lastFromVoice && app.inForeground && _pending.value == null) app.voice.startListening()
            else if (_pending.value != null && lastFromVoice && app.inForeground) app.voice.startListening()
        }
    }

    fun submit(text: String, fromVoice: Boolean) {
        app.scope.launch { handle(text, fromVoice) }
    }

    private suspend fun say(text: String, sources: List<GeminiClient.Source> = emptyList(), speak: String? = null) {
        dao.insertMessage(ChatMessage(role = "sari", text = text, sources = sources.joinToString("\n") { "${it.title}\t${it.url}" }))
        if (lastFromVoice || app.settings.speakReplies) app.voice.speak(speak ?: shortForSpeech(text))
    }

    private fun shortForSpeech(t: String): String {
        val clean = t.replace(Regex("\\[[^]]*]\\([^)]*\\)"), "").replace(Regex("[*#]"), "")
        if (clean.length <= 450) return clean
        val cut = clean.take(450)
        val end = maxOf(cut.lastIndexOf('.'), cut.lastIndexOf('!'), cut.lastIndexOf('?'))
        return (if (end > 120) cut.take(end + 1) else cut) + " Ayrıntılar ekranda."
    }

    suspend fun handle(input: String, fromVoice: Boolean) {
        val text = input.trim()
        if (text.isEmpty()) return
        // Arayuzden gelen sistem bildirimleri (sohbet kaydina kullanici mesaji olarak yazilmaz)
        if (text == "__mic_denied__") { lastFromVoice = false; say("Sesli komut için mikrofon izni gerekli. İzin vermezseniz yazarak devam edebilirsiniz."); return }
        if (text.startsWith("__voice_error__:")) { dao.insertMessage(ChatMessage(role = "system", text = text.substringAfter(':'))); return }
        lastFromVoice = fromVoice
        app.settings.lastCommand = text
        dao.insertMessage(ChatMessage(role = "user", text = text))
        _busy.value = true
        app.voice.setProcessing(true)
        try {
            val cmd = CommandParser.parse(text)
            _pending.value?.let { p ->
                when (cmd) {
                    Command.Confirm -> {
                        if (p.level == Level.HIGH) say("Bu işlem yüksek güvenlik seviyesinde. Sesli onay kabul edilmez; ekrandaki kutuya ONAYLIYORUM yazarak onaylayın.")
                        else confirmPending()
                        return
                    }
                    Command.Deny -> { _pending.value = null; say("İptal edildi, hiçbir işlem yapılmadı."); return }
                    else -> { _pending.value = null; dao.insertMessage(ChatMessage(role = "system", text = "Bekleyen işlem iptal edildi.")) }
                }
            }
            _choice.value?.let { c ->
                val idx = pickIndex(text, c.options)
                _choice.value = null
                if (idx != null) { c.onPick(idx); return }
                if (cmd == Command.Deny) { say("Tamam, vazgeçtim."); return }
            }
            followUp?.let { f ->
                followUp = null
                if (cmd == Command.Deny) { say("Tamam, vazgeçtim."); return }
                f(text); return
            }
            execute(cmd)
        } catch (e: GeminiClient.GeminiException) {
            say("Gemini hatası: ${e.message}")
        } catch (e: Exception) {
            app.logger.log("hata", "${e::class.java.simpleName}: ${e.message}")
            say("Bir hata oluştu: ${e.message ?: e::class.java.simpleName}")
        } finally {
            _busy.value = false
            app.voice.setProcessing(false)
        }
    }

    fun confirmFromUi(typed: String = "") {
        val p = _pending.value ?: return
        if (p.level == Level.HIGH && TurkishText.normalize(typed) != "onayliyorum") return
        app.scope.launch { confirmPending() }
    }

    fun cancelFromUi() {
        if (_pending.value != null) {
            _pending.value = null
            app.scope.launch { say("İptal edildi, hiçbir işlem yapılmadı.") }
        }
    }

    fun pickFromUi(i: Int) {
        val c = _choice.value ?: return
        _choice.value = null
        app.scope.launch {
            _busy.value = true
            try { c.onPick(i) } catch (e: Exception) { say("Hata: ${e.message}") } finally { _busy.value = false }
        }
    }

    fun dismissChoice() { _choice.value = null }

    private suspend fun confirmPending() {
        val p = _pending.value ?: return
        _pending.value = null
        app.logger.log("komut", "Onaylandı: ${p.title}")
        val result = try { p.run() } catch (e: Exception) { "İşlem başarısız: ${e.message}" }
        say(result)
    }

    /** Onay gerektiren veya yuksek guvenlikli islemleri kuyruga alir; serbest islemleri hemen yapar. */
    suspend fun request(level: Level, title: String, details: List<Pair<String, String>>, spoken: String, run: suspend () -> String) {
        if (level == Level.FREE) { say(run()); return }
        _pending.value = PendingAction(level, title, details, spoken, run)
        val suffix = if (level == Level.HIGH) " (Yüksek güvenlik: ekrandan yazılı onay gerekli.)" else ""
        say(spoken + suffix)
    }

    private fun pickIndex(text: String, options: List<String>): Int? {
        val n = TurkishText.normalize(text)
        val ord = listOf(
            setOf("1", "bir", "birinci", "ilk", "ilki", "birincisi"),
            setOf("2", "iki", "ikinci", "ikincisi"),
            setOf("3", "uc", "ucuncu", "ucuncusu"),
            setOf("4", "dort", "dorduncu"),
            setOf("5", "bes", "besinci"),
        )
        val w = n.split(' ')
        ord.forEachIndexed { i, s -> if (i < options.size && w.any { it in s }) return i }
        val scored = options.mapIndexed { i, o -> i to TurkishText.similarity(text, o) }.maxByOrNull { it.second }
        return scored?.takeIf { it.second >= 0.8 }?.first
    }

    private suspend fun ask(question: String, options: List<String>, onPick: suspend (Int) -> Unit) {
        _choice.value = ChoiceRequest(question, options, onPick)
        say(question + " " + options.mapIndexed { i, o -> "${i + 1}) $o" }.joinToString(", "), speak = question + " " + options.take(3).mapIndexed { i, o -> "${i + 1}. $o" }.joinToString(". "))
    }

    private suspend fun licensed(): Boolean {
        val s = app.license.refresh()
        if (s.valid) return true
        say("Bu işlem için geçerli lisans gerekiyor. ${s.text} Lisanssız modda yalnızca sohbet, bilgi ve araştırma çalışır.")
        return false
    }

    suspend fun execute(cmd: Command) {
        when (cmd) {
            Command.Help -> say(HELP)
            Command.StopSpeaking -> app.voice.stopSpeaking()
            Command.Confirm -> say("Onay bekleyen bir işlem yok.")
            Command.Deny -> say("Tamam.")
            is Command.Chat -> chat(cmd.text)
            is Command.DeviceInfo -> deviceInfo(cmd.topic)
            is Command.Research -> research(cmd.query, cmd.product)
            is Command.Remember -> remember(cmd.text)
            is Command.Teach -> teach(cmd)
            is Command.OpenApp -> if (licensed()) openApp(cmd.target)
            is Command.OpenSettings -> if (licensed()) {
                request(Level.FREE, "Ayar aç", emptyList(), "") { app.phone.openSettings(cmd.page); "Ayar ekranını açtım." }
            }
            is Command.PlayStore -> if (licensed()) {
                request(Level.FREE, "Play Store", emptyList(), "") {
                    app.apps.openPlayStore(cmd.query)
                    "Play Store'da \"${cmd.query}\" aramasını açtım. Yüklemek için Yükle düğmesine siz basın; kurulumdan sonra uygulamayı Uygulamalar sekmesinden tanıtabilirsiniz."
                }
            }
            is Command.Call -> if (licensed()) call(cmd.target)
            is Command.SendMessage -> if (licensed()) sendMessage(cmd)
            Command.ReadScreen -> if (licensed()) readScreen()
            is Command.AnalyzeScreen -> if (licensed()) analyzeScreen(cmd.question)
            is Command.ClickOnScreen -> if (licensed()) clickOnScreen(cmd.text)
            is Command.Scroll -> if (licensed()) scroll(cmd.down)
            is Command.Email -> if (licensed()) email(cmd)
            is Command.Reminder -> if (licensed()) reminder(cmd.minutes, cmd.text)
        }
    }

    // ------------------------------------------------------------------ Uygulamalar
    private suspend fun openApp(target: String) {
        when (val r = app.apps.resolve(target)) {
            is AppRepository.Resolve.Found -> request(Level.FREE, "Uygulama aç", emptyList(), "") {
                if (app.apps.launch(r.pkg)) "${r.label} açılıyor." else "${r.label} başlatılamadı."
            }
            is AppRepository.Resolve.Choose -> ask("\"$target\" için birden fazla uygulama var. Hangisini açayım?", r.options.map { it.second }) { i ->
                val (pkg, label) = r.options[i]
                say(if (app.apps.launch(pkg)) "$label açılıyor." else "$label başlatılamadı.")
            }
            AppRepository.Resolve.NotFound -> say("\"$target\" adlı bir uygulama bulamadım. Uygulamalar sekmesinden tanıtabilirsiniz ya da \"$target indir\" diyerek Play Store'da arayabilirim.")
        }
    }

    private suspend fun teach(t: Command.Teach) {
        if (!licensed()) return
        when (t.kind) {
            "group" -> {
                val g = GroupAlias(sariName = t.alias, realName = t.target)
                request(Level.CONFIRM, "Grup eşleştirmesi", listOf("SARI adı" to t.alias, "WhatsApp grubu" to t.target),
                    "\"${t.alias}\" dediğinizde \"${t.target}\" grubunu kullanacağım. Kaydedeyim mi?") {
                    app.messaging.saveGroup(g); "Grup eşleştirmesi kaydedildi."
                }
            }
            "app", "unknown" -> when (val r = app.apps.resolve(t.target)) {
                is AppRepository.Resolve.Found -> request(Level.CONFIRM, "Uygulama eşleştirmesi",
                    listOf("SARI adı" to t.alias, "Uygulama" to r.label, "Paket" to r.pkg),
                    "\"${t.alias}\" dediğinizde ${r.label} uygulamasını açacağım. Kaydedeyim mi?") {
                    app.apps.save(AppAlias(packageName = r.pkg, realLabel = r.label, sariName = t.alias, isDefault = true))
                    "Uygulama eşleştirmesi kaydedildi."
                }
                is AppRepository.Resolve.Choose -> ask("Hangi uygulamayı \"${t.alias}\" olarak kaydedeyim?", r.options.map { it.second }) { i ->
                    val (pkg, label) = r.options[i]
                    app.apps.save(AppAlias(packageName = pkg, realLabel = label, sariName = t.alias, isDefault = true))
                    say("Uygulama eşleştirmesi kaydedildi: ${t.alias} → $label.")
                }
                AppRepository.Resolve.NotFound -> say("\"${t.target}\" uygulamasını bulamadım. Uygulamalar sekmesinde listeden seçip \"${t.alias}\" adını verebilirsiniz.")
            }
            else -> say("Bu eşleştirmeyi Ayarlar > WhatsApp Grupları ve Kişiler bölümünden yapabilirsiniz.")
        }
    }

    // ------------------------------------------------------------------ Arama ve mesaj
    private suspend fun call(target: String) {
        if (!app.messaging.hasContactsPermission() && app.db.dao().contacts().isEmpty()) {
            say("Kişileri bulabilmem için Rehber iznine ihtiyacım var. Ayarlar > İzinler bölümünden verebilirsiniz.")
            return
        }
        when (val r = app.messaging.resolveTarget(target, includeGroups = false)) {
            is Matcher.Result.Single -> confirmCall(r.item)
            is Matcher.Result.Ambiguous -> ask("Benzer isimde birden fazla kişi var. Hangisini arayayım?", r.options.map { it.candidate.label }) { i ->
                confirmCall(r.options[i].candidate.item)
            }
            Matcher.Result.None -> say("\"$target\" adlı bir kişi bulamadım.")
        }
    }

    private suspend fun confirmCall(t: Messaging.Target) {
        val c = t as? Messaging.Target.Contact ?: return say("Gruplar aranamaz.")
        request(Level.CONFIRM, "Telefon araması", listOf("Kişi" to c.name, "Numara" to c.phone), "${c.name}, ${c.phone} aranacak. Arayayım mı?") {
            app.messaging.call(c.phone, direct = true)
            if (app.messaging.hasCallPermission()) "${c.name} aranıyor." else "Arama izni olmadığı için numara çevirme ekranını açtım; aramayı siz başlatın."
        }
    }

    private suspend fun sendMessage(cmd: Command.SendMessage) {
        var targetName = cmd.target
        var body = if (cmd.target.isNotBlank()) cmd.message else ""
        if (targetName.isBlank()) {
            val split = CommandParser.splitMessage(cmd.message, app.messaging.allNames())
            if (split != null) { targetName = split.first; body = split.second }
            else if (app.gemini.isConfigured) {
                val js = extractJson(app.gemini.generate(
                    "Kullanıcının cümlesinden mesaj alıcısını ve gönderilecek mesaj metnini çıkar. Sadece JSON döndür: {\"target\":\"...\",\"message\":\"...\"}. Mesajı uydurma; cümlede yoksa boş bırak.",
                    listOf(GeminiClient.Turn("user", cmd.message)), temperature = 0.1).text)
                targetName = js?.optString("target").orEmpty()
                body = js?.optString("message").orEmpty()
            }
        }
        if (targetName.isBlank()) {
            say("Mesajı kime göndereyim? Önce Ayarlar > WhatsApp Grupları ve Kişiler bölümünden grubu tanıtabilirsiniz.")
            followUp = { who -> sendMessage(Command.SendMessage(who, body)) }
            return
        }
        when (val r = app.messaging.resolveTarget(targetName)) {
            is Matcher.Result.Single -> withBody(r.item, body)
            is Matcher.Result.Ambiguous -> ask("\"$targetName\" için birden fazla eşleşme var. Hangisine yazayım?", r.options.map { it.candidate.label }) { i ->
                withBody(r.options[i].candidate.item, body)
            }
            Matcher.Result.None -> say("\"$targetName\" adlı bir grup veya kişi bulamadım. WhatsApp grubunu Ayarlar > WhatsApp Grupları bölümünden tanıtabilirsiniz.")
        }
    }

    private suspend fun withBody(t: Messaging.Target, body: String) {
        if (body.isBlank()) {
            say("Ne yazmamı istersiniz?")
            followUp = { text -> confirmMessage(t, text.trim()) }
        } else confirmMessage(t, body)
    }

    private suspend fun confirmMessage(t: Messaging.Target, body: String) {
        when (t) {
            is Messaging.Target.Group -> request(Level.CONFIRM, "WhatsApp grup mesajı",
                listOf("SARI adı" to t.g.sariName, "Gerçek grup" to t.g.realName, "Mesaj" to body),
                "${t.g.sariName}, ${t.g.realName} grubuna şu mesaj gönderilecek: $body Göndereyim mi?") {
                app.messaging.sendWhatsAppToGroup(t.g, body)
            }
            is Messaging.Target.Contact -> request(Level.CONFIRM, "WhatsApp mesajı",
                listOf("Kişi" to t.name, "Numara" to t.phone, "Mesaj" to body),
                "${t.name} kişisine WhatsApp'tan şu mesaj gönderilecek: $body Göndereyim mi?") {
                app.messaging.sendWhatsAppToContact(t.phone, body)
            }
        }
    }

    // ------------------------------------------------------------------ Ekran
    private fun captureOrNull(): ScreenCapture? = SariAccessibilityService.lastCapture?.takeIf { System.currentTimeMillis() - it.time < 10 * 60_000 }

    private suspend fun readScreen() {
        if (SariAccessibilityService.instance == null) return say(ACCESS_HELP)
        val cap = captureOrNull() ?: return say("Henüz okunacak bir ekran yok. Okutmak istediğiniz uygulamadayken erişilebilirlik düğmesine (SARI) basın, sonra bana \"ekranda ne yazıyor\" deyin.")
        val text = cap.text.ifBlank { "(Erişilebilir metin bulunamadı. Uygulama içeriğini erişilebilirlik servisine açmıyor olabilir.)" }
        say("${cap.appLabel} ekranında yazanlar:\n$text")
    }

    private suspend fun analyzeScreen(question: String) {
        if (SariAccessibilityService.instance == null) return say(ACCESS_HELP)
        if (!app.gemini.isConfigured) return say("Görsel analiz için Gemini API anahtarı gerekli.")
        val cap = captureOrNull() ?: return say("Analiz edilecek ekran yok. İlgili uygulamadayken erişilebilirlik düğmesine (SARI) basın.")
        val png = cap.png
        request(Level.CONFIRM, "Ekranı Gemini'ye gönder",
            listOf("Uygulama" to cap.appLabel, "Gönderilecek" to if (png != null) "Ekran görüntüsü + ekran metni" else "Yalnızca ekran metni", "Alıcı" to "Google Gemini API"),
            "${cap.appLabel} ekranının ${if (png != null) "görüntüsü" else "metni"} analiz için Google Gemini'ye gönderilecek. Hassas bilgi varsa göndermeyin. Onaylıyor musunuz?") {
            val r = app.gemini.generate(
                "Sen SARI'sın. Kullanıcının telefon ekranını Türkçe ve kısa yorumla. Ekranda olmayan bilgiyi uydurma.",
                listOf(GeminiClient.Turn("user", "$question\n\nEkran metni:\n${cap.text.take(3000)}")),
                imagePng = png,
            )
            r.text
        }
    }

    private suspend fun clickOnScreen(text: String) {
        val svc = SariAccessibilityService.instance ?: return say(ACCESS_HELP)
        val cap = captureOrNull()
        request(Level.CONFIRM, "Ekrana dokun", listOf("Uygulama" to (cap?.appLabel ?: "önceki uygulama"), "Hedef" to text),
            "${cap?.appLabel ?: "Önceki uygulamada"} \"$text\" öğesine dokunacağım. Onaylıyor musunuz?") {
            moveToBack?.invoke()
            delay(1200)
            val targets = svc.findTargets(text)
            val strong = targets.filter { it.score >= Matcher.STRONG }
            val msg = when {
                strong.isEmpty() -> "\"$text\" ekranda bulunamadı; dokunmadım."
                strong.size > 1 && strong[0].score - strong[1].score < Matcher.GAP -> "Ekranda \"$text\" ile eşleşen birden fazla öğe var (${strong.take(3).joinToString { it.label }}); güvenlik için dokunmadım."
                svc.click(strong[0].node) -> "\"${strong[0].label}\" öğesine dokundum."
                else -> "\"${strong[0].label}\" öğesine dokunulamadı."
            }
            Notifier.show(app, 3001, "SARI", msg)
            msg
        }
    }

    private suspend fun scroll(down: Boolean) {
        val svc = SariAccessibilityService.instance ?: return say(ACCESS_HELP)
        request(Level.CONFIRM, "Kaydır", listOf("Yön" to if (down) "Aşağı" else "Yukarı"), "Önceki uygulamada ${if (down) "aşağı" else "yukarı"} kaydırayım mı?") {
            moveToBack?.invoke(); delay(1000)
            if (svc.scroll(down)) "Kaydırdım." else "Kaydırma yapılamadı."
        }
    }

    // ------------------------------------------------------------------ Bilgi, arastirma, sohbet
    private suspend fun deviceInfo(topic: String) {
        val (title, items) = app.phone.topic(topic)
        val list = items.joinToString("\n") { "• ${it.label}: ${it.value}" }
        if (topic in setOf("isi", "performans", "uygulamalar") && app.gemini.isConfigured) {
            val analysis = runCatching {
                app.gemini.generate(
                    "Sen SARI'sın, Türkçe konuşan telefon asistanısın. SADECE verilen ölçümlere dayanarak kısa (en fazla 5 madde) analiz ve öneri yaz. 'Erişilemiyor' olan değerleri tahmin etme. Uygulama başına pil tüketimi verisi yoksa bunu açıkça söyle.",
                    listOf(GeminiClient.Turn("user", "Cihaz: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}\n$title\n$list")), temperature = 0.3,
                ).text
            }.getOrNull()
            say("$title\n$list" + (analysis?.let { "\n\nSARI analizi:\n$it" } ?: ""), speak = analysis ?: "$title bilgilerini ekrana yazdım.")
        } else {
            val speak = items.take(3).joinToString(". ") { "${it.label} ${it.value}" }
            say("$title\n$list", speak = speak)
        }
    }

    private suspend fun research(query: String, product: Boolean) {
        if (!app.gemini.isConfigured) {
            request(Level.FREE, "Web araması", emptyList(), "") {
                app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                "Gemini bağlı olmadığı için araştırmayı tarayıcıda açtım. Kaynaklı özet için Ayarlar > Gemini API bölümünden anahtar ekleyin."
            }
            return
        }
        val date = SimpleDateFormat("d MMMM yyyy HH:mm", Locale("tr")).format(Date())
        val sys = if (product) PRODUCT_PROMPT.replace("{DATE}", date) else RESEARCH_PROMPT.replace("{DATE}", date)
        val r = app.gemini.generate(sys, listOf(GeminiClient.Turn("user", query)), useSearch = true, temperature = 0.3)
        val note = if (r.sources.isEmpty()) "\n\n⚠️ Bu yanıt için web kaynağı döndürülmedi; bilgiler modelin genel bilgisidir ve güncel olmayabilir." else ""
        say("${r.text}$note\n\nAraştırma zamanı: $date", r.sources)
    }

    private suspend fun remember(text: String) {
        if (app.settings.blockSensitiveMemory && SENSITIVE.containsMatchIn(TurkishText.normalize(text))) {
            say("Bu bilgi hassas görünüyor (şifre, kart, kimlik vb.). Hassas bilgi kaydı kapalı olduğu için kaydetmedim.")
            return
        }
        dao.insertNote(MemoryNote(kind = "bilgi", text = text))
        say("Kaydettim. Ayarlar > Hafıza bölümünden görebilir, düzenleyebilir veya silebilirsiniz.")
    }

    private suspend fun reminder(minutes: Int, text: String) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        val a = Automation(type = "reminder", label = text, at = at)
        val id = dao.insertAutomation(a)
        Automations.schedule(app, a.copy(id = id))
        val time = SimpleDateFormat("HH:mm", Locale("tr")).format(Date(at))
        say("Tamam, saat $time'da \"$text\" diye hatırlatacağım.")
    }

    private suspend fun email(cmd: Command.Email) {
        when (cmd.action) {
            "yaz" -> request(Level.FREE, "E-posta taslağı", emptyList(), "") {
                app.email.compose("", "", cmd.body)
                "E-posta taslağını mail uygulamanızda açtım. Alıcıyı ve metni kontrol edip Gönder'e siz basın."
            }
            else -> request(Level.FREE, "Gelen kutusu", emptyList(), "") {
                if (app.email.openInbox()) "Gelen kutunuzu açtım. Not: Bu sürümde SARI mailleri kendisi okuyamaz; Gmail API bağlantısı (Google OAuth) henüz kurulmadı."
                else "Mail uygulaması bulunamadı."
            }
        }
    }

    private suspend fun chat(text: String) {
        if (!app.gemini.isConfigured) {
            say("Bu soruyu yanıtlamak için Gemini bağlantısı gerekiyor. Ayarlar > Gemini API bölümünden kendi API anahtarınızı ekleyin. Gemini olmadan da uygulama açma, cihaz bilgisi, arama ve mesaj gibi komutlar çalışır. \"Yardım\" diyerek komutları görebilirsiniz.")
            return
        }
        val notes = dao.notes().take(30).joinToString("\n") { "- ${it.text}" }
        val apps = dao.apps().joinToString(", ") { it.sariName }
        val groups = dao.groups().joinToString(", ") { "${it.sariName}=${it.realName}" }
        val sys = CHAT_PROMPT + "\n\nKullanıcının kaydettiği bilgiler:\n${notes.ifBlank { "(yok)" }}\nTanıtılmış uygulamalar: ${apps.ifBlank { "(yok)" }}\nTanıtılmış gruplar: ${groups.ifBlank { "(yok)" }}\nTarih: ${SimpleDateFormat("d MMMM yyyy, EEEE HH:mm", Locale("tr")).format(Date())}"
        val hist = dao.lastMessages(14).reversed().filter { it.role != "system" }
            .map { GeminiClient.Turn(if (it.role == "user") "user" else "model", it.text) }
            .let { h -> if (h.isNotEmpty() && h.first().role == "model") h.drop(1) else h }
        val r = app.gemini.generate(sys, hist.ifEmpty { listOf(GeminiClient.Turn("user", text)) })
        val action = parseAction(r.text)
        if (action != null) {
            app.logger.log("komut", "Gemini önerisi: $action")
            execute(action)
        } else say(r.text, r.sources)
    }

    private fun extractJson(t: String): JSONObject? = ActionProtocol.extractJson(t)
    private fun parseAction(t: String): Command? = ActionProtocol.parse(t)

    companion object {
        val SENSITIVE = Regex("\\b(sifre|parola|password|pin|iban|kart|kredi karti|cvv|tc kimlik|kimlik no|hesap no)")

        const val ACCESS_HELP = "Bunun için SARI Ekran Asistanı erişilebilirlik iznini açmanız gerekiyor: Ayarlar > İzinler > Erişilebilirlik. Xiaomi/HyperOS'ta önce Uygulama bilgisi > ⋮ > \"Kısıtlanmış ayarlara izin ver\" seçeneğini açmanız gerekebilir."

        const val HELP = """Yapabileceklerim:
• "YouTube'u aç", "WhatsApp'ı aç"
• "Telefonumda ne kadar RAM var?", "Pil durumunu göster", "Telefonum neden ısınıyor?"
• "Wi-Fi ayarlarını aç", "Uygulama izinlerimi göster"
• "Ahmet'i ara" (onaylı)
• "Grup 1'e yarın saat 08.00'de toplantı olduğunu yaz" (onaylı)
• "Türkiye'deki en iyi oyun telefonlarını araştır", "30 bin TL bütçeyle telefon öner"
• "WhatsApp indir" (Play Store açılır)
• "Ekranda ne yazıyor?", "Ekranı analiz et", "Kaydet butonuna bas" (erişilebilirlik izni ile)
• "10 dakika sonra ilacı hatırlat", "Hatırla: arabanın plakası 34 ABC 12"
• "Grup 1 dediğimde GOSB GÜVENLİK grubunu kullan"
• "Son maillerimi kontrol et", "Sus" """

        const val CHAT_PROMPT = """Sen SARI'sın: ERHAN YAMAN tarafından tasarlanmış, Türkçe konuşan kişisel Android telefon asistanı.
Kısa, doğal ve samimi Türkçe yanıt ver. Bilmediğin veya emin olmadığın şeyi uydurma.
Eğer kullanıcı telefonda bir İŞLEM istiyorsa (uygulama açma, arama, mesaj, web araştırması, Play Store, cihaz bilgisi, ayar açma, ekran okuma, hatırlatma, not kaydetme, e-posta), cevabın SADECE tek satır olsun:
ACTION:{"type":"...","target":"...","message":"...","query":"...","topic":"...","page":"...","minutes":0,"product":false}
type değerleri: open_app, call, send_message, research, play_store, device_info, open_settings, read_screen, reminder, remember, email_compose, email_inbox.
topic: ram|depolama|pil|isi|ag|ekran|performans|uygulamalar|genel. page: wifi|bluetooth|izinler|pil|ekran|ses|depolama|genel.
Güncel bilgi, haber, fiyat gerektiren sorularda type=research kullan. İşlemleri sen yapmazsın; SARI'nın güvenlik katmanı doğrular ve kullanıcıdan onay alır."""

        const val RESEARCH_PROMPT = """Sen SARI'nın internet araştırma motorusun. Tarih: {DATE}.
Google aramasıyla birden fazla kaynağı incele, Türkçe ve öz bir özet yaz.
Kurallar: Kaynaklarda olmayan bilgiyi uydurma. Güncel bilgi ile genel bilgini ayır ("Güncel kaynaklara göre…" / "Genel bilgi olarak…").
Tarih ve güncellik belirt. Çelişen kaynakları belirt. Bir haberin doğruluğu soruluyorsa doğrulayan/yalanlayan kaynakları ayrı yaz."""

        const val PRODUCT_PROMPT = """Sen SARI'nın PRODUCT INTELLIGENCE (ürün karşılaştırma) modülüsün. Tarih: {DATE}.
Google aramasıyla Türkiye'deki güncel mağaza ve inceleme kaynaklarını tara. Her önerilen ürün için şu başlıkları kullan:
1. Ürün adı 2. Güncel fiyat (kaynakta görüldüğü tarih ile; bulunamazsa "fiyat bulunamadı") 3. Satıcı 4. Teknik özellikler 5. Avantajlar 6. Dezavantajlar 7. Kullanıcı yorumları (özet) 8. Alternatifler 9. Kaynaklar 10. Sonuç ve öneri.
Kurallar: Fiyat ve stok bilgisini ASLA uydurma. Sponsorlu/reklam içerikleri bağımsız incelemelerden ayır ve belirt. Bütçe verildiyse bütçeyi aşan ürünü öneri olarak sunma. En fazla 4 ürün."""
    }
}
