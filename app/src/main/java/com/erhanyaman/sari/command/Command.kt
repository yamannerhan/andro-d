package com.erhanyaman.sari.command

/** Ayristirilmis kullanici niyeti. Komut motoru bunu dogrular, izin/onay kontrolunden gecirir. */
sealed class Command {
    data class OpenApp(val target: String) : Command()
    data class OpenSettings(val page: String) : Command() // wifi | bluetooth | izinler | pil | ekran | ses | depolama | genel
    data class DeviceInfo(val topic: String) : Command() // ram | depolama | pil | ag | ekran | isi | performans | genel | uygulamalar
    data class Call(val target: String) : Command()
    data class SendMessage(val target: String, val message: String, val app: String = "whatsapp") : Command()
    data class Research(val query: String, val product: Boolean) : Command()
    data class PlayStore(val query: String) : Command()
    object ReadScreen : Command()
    data class AnalyzeScreen(val question: String) : Command()
    data class ClickOnScreen(val text: String) : Command()
    data class Scroll(val down: Boolean) : Command()
    data class Email(val action: String, val target: String = "", val body: String = "") : Command() // kontrol | yaz | ac
    data class Remember(val text: String) : Command()
    /** "Grup 1 dediğimde GOSB GÜVENLİK grubunu kullan" / "YT dediğimde YouTube Vanced aç" */
    data class Teach(val alias: String, val target: String, val kind: String) : Command() // group | app | contact | unknown
    data class Reminder(val minutes: Int, val text: String) : Command()
    object Confirm : Command()
    object Deny : Command()
    object StopSpeaking : Command()
    object Help : Command()
    data class Chat(val text: String) : Command()
}

/**
 * Yerel (cevrimdisi) Turkce komut ayristirici. Gemini olmadan da temel komutlar calisir.
 * Belirsiz/serbest cumleler Chat olarak Gemini'ye gider; Gemini bir eylem onerirse
 * bu eylem yine ayni dogrulama ve onay hattindan gecer.
 */
object CommandParser {
    private val wake = Regex("^(hey |hey |ok )?sari\\b[ ,]*")

    private val confirmWords = setOf("evet", "evet gonder", "gonder", "onayla", "onayliyorum", "tamam gonder", "evet ara", "ara evet", "tamam", "olur", "evet yap", "yap", "devam")
    private val denyWords = setOf("hayir", "iptal", "vazgec", "gonderme", "dur iptal", "yapma", "istemiyorum", "iptal et")

    fun stripWake(text: String): String {
        val n = TurkishText.normalize(text)
        val m = wake.find(n) ?: return text.trim()
        // orijinal metinden ayni sayida kelime at
        val dropWords = m.value.trim().split(' ').filter { it.isNotEmpty() }.size
        return text.trim().split(Regex("\\s+")).drop(dropWords).joinToString(" ").trim(' ', ',')
    }

    fun parse(input: String): Command {
        val text = stripWake(input)
        val n = TurkishText.normalize(text)
        if (n.isEmpty()) return Command.Help
        if (n in confirmWords) return Command.Confirm
        if (n in denyWords) return Command.Deny
        if (n in setOf("sus", "dur", "sessiz ol", "konusmayi kes", "yeter")) return Command.StopSpeaking
        if (n in setOf("yardim", "neler yapabilirsin", "komutlar", "ne yapabilirsin")) return Command.Help

        // Hatirlat: "10 dakika sonra ilaci hatirlat"
        Regex("^(\\d+) (dakika|dk|saat) sonra (.+?) ?(hatirlat|hatirla|uyar)?$").find(n)?.let { m ->
            if (n.contains("hatirlat") || n.contains("uyar")) {
                val k = m.groupValues[1].toInt() * (if (m.groupValues[2] == "saat") 60 else 1)
                val origWords = text.split(Regex("\\s+"))
                val body = origWords.drop(3).joinToString(" ").replace(Regex("(?i)\\s*(hatırlat|hatirlat|uyar)\\S*$"), "")
                return Command.Reminder(k, body.ifBlank { "Hatırlatma" })
            }
        }
        // Ogretme: "<ad> dedigimde <hedef> (grubunu|uygulamasini|kisisini) (kullan|ac)"
        Regex("^(.+?) (dedigimde|dersem|deyince) (.+?)( (grubunu|grubuna|grubu|uygulamasini|uygulamayi|uygulamasi|kisisini|kisiyi))?( (kullan|ac|anla|sec|baslat))?$").find(n)?.let { m ->
            val words = text.trim().trim('.', '!').split(Regex("\\s+"))
            val aCount = m.groupValues[1].split(' ').size
            val tCount = m.groupValues[3].split(' ').size
            val alias = words.take(aCount).joinToString(" ").trim('"', '\'', '“', '”')
            val target = words.drop(aCount + 1).take(tCount).joinToString(" ").trim('"', '\'', '“', '”')
            val kindWord = m.groupValues[5]
            val kind = when {
                kindWord.startsWith("grub") -> "group"
                kindWord.startsWith("uygulama") || m.groupValues[7] in setOf("ac", "baslat") -> "app"
                kindWord.startsWith("kisi") -> "contact"
                else -> "unknown"
            }
            return Command.Teach(alias, target, kind)
        }
        // Hafiza: "hatirla: ..." / "bunu hatirla ..."
        Regex("^(bunu )?(hatirla|aklinda tut|unutma|not al)\\b").find(n)?.let {
            val body = text.split(Regex("\\s+")).drop(it.value.split(' ').size).joinToString(" ").trim(':', ' ')
            if (body.isNotBlank()) return Command.Remember(body)
        }

        // Ayar sayfalari (uygulama acmadan once kontrol edilir)
        if (Regex("\\b(ayar|ayarlar|ayarlari|ayarlarini)\\b").containsMatchIn(n) && Regex("\\b(ac|goster|git)\\b").containsMatchIn(n)) {
            val page = when {
                n.contains("wifi") || n.contains("wi fi") || n.contains("kablosuz") -> "wifi"
                n.contains("bluetooth") -> "bluetooth"
                n.contains("izin") -> "izinler"
                n.contains("pil") || n.contains("batarya") -> "pil"
                n.contains("ekran") -> "ekran"
                n.contains("ses") -> "ses"
                n.contains("depolama") -> "depolama"
                n.contains("erisilebilirlik") -> "erisilebilirlik"
                else -> "genel"
            }
            return Command.OpenSettings(page)
        }
        if (n.contains("uygulama izinlerimi") || n.contains("izinlerimi goster")) return Command.OpenSettings("izinler")

        // Ekran
        if (Regex("ekranda (ne|neler) (yaziyor|var)|ekrani oku|ekrandakini oku").containsMatchIn(n)) return Command.ReadScreen
        if (Regex("ekrani (analiz|yorumla|incele)|ekranda ne goruyorsun").containsMatchIn(n)) return Command.AnalyzeScreen(text)
        Regex("^(.+?) (butonuna|dugmesine|yazisina|secenegine) (bas|tikla|dokun)$").find(n)?.let { m ->
            val words = text.split(Regex("\\s+"))
            val count = m.groupValues[1].split(' ').size
            return Command.ClickOnScreen(words.take(count).joinToString(" ").trim('"', '\'', '“', '”'))
        }
        if (Regex("^(asagi|asagiya) (kaydir|in)").containsMatchIn(n)) return Command.Scroll(true)
        if (Regex("^(yukari|yukariya) (kaydir|cik)").containsMatchIn(n)) return Command.Scroll(false)

        // E-posta
        if (Regex("\\b(mail|eposta|e posta|gmail|spam|gelen kutusu|cop kutusu)").containsMatchIn(n)) {
            return when {
                Regex("\\b(gonder|yaz|at)\\b").containsMatchIn(n) -> {
                    val target = Regex("^(.+?) (kisisine |adresine )?(mail|eposta|e posta)").find(n)?.groupValues?.get(1).orEmpty()
                    Command.Email("yaz", target.removeSuffix("ye").removeSuffix("e").removeSuffix("a").trim())
                }
                else -> Command.Email("kontrol")
            }
        }

        // Mesaj: "<hedef>'e/grubuna ... yaz|gonder|mesaj at|haber ver"
        if (Regex("\\b(yaz|gonder|mesaj at|mesaj gonder|mesaj hazirla|haber ver|ilet)\\b").containsMatchIn(n) &&
            !Regex("\\b(mail|eposta)\\b").containsMatchIn(n)
        ) {
            return Command.SendMessage(target = "", message = text) // hedef/metin cozumu kayitli adlarla yapilir
        }

        // Cihaz bilgisi
        deviceTopic(n)?.let { return Command.DeviceInfo(it) }

        // Arama (telefon)
        if (Regex("\\b(ara|aramasini yap|telefonla ara)$").containsMatchIn(n) && !n.contains("internet")) {
            val words = text.split(Regex("\\s+"))
            val target = words.dropLast(1).joinToString(" ").replace(Regex("(?i)\\b(beni|bana)\\b"), "").trim()
            if (target.isNotBlank()) return Command.Call(target.replace(Regex("['’][\\p{L}]+$"), "").trim())
        }

        // Play Store: "whatsapp indir", "x uygulamasini yukle"
        Regex("^(.+?) (uygulamasini |uygulamasi )?(indir|yukle|kur)$").find(n)?.let { m ->
            val count = m.groupValues[1].split(' ').size
            return Command.PlayStore(text.split(Regex("\\s+")).take(count).joinToString(" ").replace(Regex("['’][\\p{L}]+$"), ""))
        }

        // Arastirma / urun
        val productWords = Regex("\\b(fiyat|en ucuz|en uygun|butce|\\d+ ?bin|tl|alinir mi|karsilastir|oner|laptop|telefon|kulaklik|urun|model|en iyi|magaza)")
        if (Regex("\\b(arastir|arastirma yap|internette|webde|googleda|haber|haberi|haberin|bul|karsilastir|oner|guncel|alinir mi|neler oldu|son dakika|bu hafta|dogru mu)\\b").containsMatchIn(n)) {
            val q = text.replace(Regex("(?i)\\b(internette|araştırma yap|araştır|bul)\\b"), "").trim().ifBlank { text }
            return Command.Research(q, productWords.containsMatchIn(n))
        }

        // Uygulama ac: "<ad> ac", "<ad>'i ac", "<ad> uygulamasini ac", "ac <ad>"
        Regex("^(.+?) (uygulamasini |uygulamasi )?(ac|baslat|calistir)$").find(n)?.let { m ->
            val count = m.groupValues[1].split(' ').size
            val target = text.split(Regex("\\s+")).take(count).joinToString(" ").replace(Regex("['’][\\p{L}]+$"), "").trim()
            return Command.OpenApp(target)
        }
        Regex("^(ac|baslat) (.+)$").find(n)?.let { m -> return Command.OpenApp(m.groupValues[2]) }

        return Command.Chat(text)
    }

    private fun deviceTopic(n: String): String? {
        val question = Regex("\\b(ne kadar|kac|nedir|durumu|durumunu|goster|soyle|bilgi|hakkinda|nasil|neden|hangi|analiz|var mi)\\b").containsMatchIn(n)
        if (!question) return null
        return when {
            Regex("\\bram\\b|\\bbellek\\b").containsMatchIn(n) -> "ram"
            Regex("depolama|bos alan|hafiza alan").containsMatchIn(n) -> "depolama"
            Regex("isiniyor|sicaklik|isi\\b").containsMatchIn(n) -> "isi"
            Regex("cok pil|pil tuket|pil yiyen|sarj tuket").containsMatchIn(n) -> "uygulamalar"
            Regex("\\bpil\\b|batarya|sarj").containsMatchIn(n) -> "pil"
            Regex("performans").containsMatchIn(n) -> "performans"
            Regex("wifi|wi fi|internet baglanti|\\bag\\b|mobil veri|bluetooth").containsMatchIn(n) -> "ag"
            Regex("ekran|cozunurluk|yenileme").containsMatchIn(n) -> "ekran"
            Regex("islemci|cpu|android surum|model|telefonum hakkinda|cihaz bilgi").containsMatchIn(n) -> "genel"
            else -> null
        }
    }

    /**
     * Mesaj cumlesinden hedefi (kayitli ad) ve mesaj metnini ayirir.
     * names: kayitli grup/kisi adlari ve takma adlari. Doner: (eslesen ad, mesaj metni) veya null.
     */
    fun splitMessage(text: String, names: List<String>): Pair<String, String>? {
        val orig = stripWake(text).split(Regex("\\s+")).filter { it.isNotEmpty() }
        val norm = orig.map { TurkishText.normalize(it) }
        var best: Triple<String, Int, Int>? = null // ad, baslangic, bitis(dahil degil)
        var bestScore = 0.0
        for (name in names) {
            val nw = TurkishText.words(name)
            if (nw.isEmpty()) continue
            for (start in 0..(norm.size - nw.size)) {
                var ok = true
                var score = 0.0
                for (k in nw.indices) {
                    val w = norm[start + k]
                    val t = nw[k]
                    val m = when {
                        w == t -> 1.0
                        w.startsWith(t) && w.length - t.length <= 5 -> 0.93 // ek: grubuna, 1e, ahmete
                        t.length >= 4 && TurkishText.ratio(w, t) >= 0.8 -> 0.85
                        else -> 0.0
                    }
                    if (m == 0.0) { ok = false; break }
                    score += m
                }
                if (ok) {
                    val s = score / nw.size + nw.size * 0.01 + (if (start == 0) 0.02 else 0.0)
                    if (s > bestScore) { bestScore = s; best = Triple(name, start, start + nw.size) }
                }
            }
        }
        val (name, s, e) = best ?: return null
        val filler = setOf("grubuna", "grubu", "gruba", "grup", "kisisine", "mesaj", "mesajı", "mesaji", "whatsapptan", "whatsapp'tan", "whatsappdan", "şunu", "sunu", "diye")
        var msg = (orig.subList(0, s) + orig.subList(e, orig.size)).toMutableList()
        while (msg.isNotEmpty() && TurkishText.normalize(msg.first()) in filler.map { TurkishText.normalize(it) }) msg.removeAt(0)
        val tailVerbs = Regex("^(yaz|gonder|at|ilet|hazirla|haber|ver|mesaj|olarak|de|diye)$")
        while (msg.isNotEmpty() && tailVerbs.matches(TurkishText.normalize(msg.last()))) msg.removeAt(msg.lastIndex)
        // "... toplanti oldugunu" -> "... toplantı var."
        if (msg.isNotEmpty() && TurkishText.normalize(msg.last()).matches(Regex("oldugunu|olacagini"))) {
            msg[msg.lastIndex] = if (TurkishText.normalize(msg.last()) == "oldugunu") "var" else "olacak"
        }
        var body = msg.joinToString(" ").trim().trim(',', ':', ' ')
        if (body.isNotEmpty()) {
            body = body.replaceFirstChar { it.titlecase(java.util.Locale("tr", "TR")) }
            if (!body.last().let { it == '.' || it == '!' || it == '?' }) body += "."
        }
        return name to body
    }
}
