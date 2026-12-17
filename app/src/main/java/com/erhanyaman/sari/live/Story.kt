package com.erhanyaman.sari.live

import com.erhanyaman.sari.R
import com.erhanyaman.sari.command.TurkishText

/**
 * DEDE'nin uzun hikayeleri: metin modeli (gerekirse internette arayarak) her seferinde FARKLI ve uzun bir hikaye yazar;
 * hikaye konusanlara gore parcalara bolunur. Uygulama her parcadan once ses rengini (kral, cocuk, kadin...) tam
 * yerinde degistirir, hikayeye ozel fon (orman, deniz, gece...) ve efektleri (kapi, kosma, korku...) calar.
 */
object Story {
    data class Part(val voice: String, val text: String, val effect: String = "")
    data class Script(val title: String, val bg: String, val parts: List<Part>)

    val VOICES = mapOf("anlatici" to "normal", "kral" to "kral", "cocuk" to "cocuk", "kadin" to "kadin", "dev" to "dev", "cadi" to "cadi", "yasli" to "yasli", "genc" to "ince")
    val EFFECTS = listOf("kapi", "kosma", "korku", "ciglik", "patlama", "sihir", "zil", "horlama", "kahkaha", "aglama", "alkis", "davul", "islik", "sasirma", "oturma")

    /** Hikaye fonu icin Audius aramasi (enstrumantal). */
    fun fonQuery(bg: String): String = when (TurkishText.normalize(bg)) {
        "orman" -> "forest ambient instrumental"; "deniz" -> "ocean ambient instrumental"; "yagmur" -> "rain ambient"; "gece" -> "night ambient instrumental"
        "mistik" -> "mystical ambient fantasy"; "ates" -> "campfire ambient"; "oyun" -> "playful children instrumental"; else -> "calm piano ambient"
    }

    fun ambience(bg: String): Int? = when (TurkishText.normalize(bg)) {
        "orman" -> R.raw.amb_orman; "deniz" -> R.raw.amb_deniz; "yagmur" -> R.raw.amb_yagmur; "gece" -> R.raw.amb_gece
        "mistik" -> R.raw.amb_mistik; "ates" -> R.raw.amb_ates; "oyun" -> R.raw.amb_oyun; "sakin" -> R.raw.amb_sakin
        else -> null
    }

    /** "kısa" -> kisa, "uzun" -> uzun, yoksa orta uzunluk. */
    fun length(request: String): String {
        val n = com.erhanyaman.sari.command.TurkishText.normalize(request)
        return when {
            Regex("\\bkisa(cik|ca)?\\b").containsMatchIn(n) -> "KISA anlat: 250-400 kelime"
            n.contains("uzun") || n.contains("detayli") || n.contains("bastan sona") -> "UZUN anlat: 1200-1600 kelime"
            else -> "Orta uzunlukta anlat: 600-900 kelime"
        }
    }

    fun prompt(request: String, told: List<String>): String = """
Sen DEDE'sin: Anadolu'nun bilge, sıcak, şiveli dedesi. Kullanıcı senden hikâye istedi: "$request"
Her seferinde FARKLI bir hikâye seç. Daha önce anlattıkların (bunları ve benzerlerini ASLA tekrar etme): ${if (told.isEmpty()) "yok" else told.joinToString("; ")}.
Kaynak çeşitli olsun: Anadolu halk masalları, Dede Korkut, Keloğlan, Nasreddin Hoca, Mesnevi kıssaları, Türk efsaneleri, Orta Asya destanları, dünya halk masalları, az bilinen hikâyeler; kullanıcı belli bir hikâye istediyse onu anlat.
${length(request)}; betimlemeli, diyaloglu, merak uyandırıcı; başı, ortası, sonu tam olsun ve sonunda kısa bir ders/nasihat ver. DEDE ağzıyla ("evlat", "torunum", "bir varmış bir yokmuş") anlat.
ÇIKTI BİÇİMİ — başka HİÇBİR şey yazma, markdown kullanma:
BASLIK: <hikâyenin adı>
FON: <orman|deniz|yagmur|gece|mistik|ates|oyun|sakin>
Ardından her satır bir parça: <SES>: <metin>
SES şunlardan biri: anlatici, kral, cocuk, kadin, dev, cadi, yasli, genc. Karakter konuşurken o karakterin sesi, anlatırken anlatici.
Uygun yerlere ayrı satırda efekt koy: EFEKT: <${EFFECTS.joinToString("|")}> (toplam 3-8 efekt, abartma).
""".trimIndent()

    fun parse(text: String): Script? {
        var title = ""; var bg = "sakin"
        val parts = ArrayList<Part>()
        for (raw in text.lines()) {
            val line = raw.trim().trimStart('-', '*', '•').trim().replace("**", "")
            if (line.isBlank()) continue
            val k = line.substringBefore(':').trim(); val v = line.substringAfter(':', "").trim()
            val key = TurkishText.normalize(k)
            when {
                key == "baslik" -> title = v
                key == "fon" -> bg = TurkishText.normalize(v)
                key == "efekt" -> TurkishText.normalize(v).split(' ').firstOrNull { it in EFFECTS }?.let { e -> parts += Part("", "", e) }
                key in VOICES && v.isNotBlank() -> parts += Part(key, v)
                else -> if (line.length > 20 && !line.contains(':')) parts += Part("anlatici", line)
            }
        }
        val speech = parts.filter { it.text.isNotBlank() }
        if (speech.sumOf { it.text.length } < 250) return null
        return Script(title.ifBlank { "Hikâye" }, bg, merge(parts))
    }

    /** Ayni sesin ardisik parcalarini birlestirir (en fazla ~700 harf) — daha akici anlatim, daha az bekleme. */
    fun merge(parts: List<Part>): List<Part> {
        val out = ArrayList<Part>()
        for (p in parts) {
            val last = out.lastOrNull()
            if (p.effect.isEmpty() && last != null && last.effect.isEmpty() && last.voice == p.voice && last.text.length + p.text.length < 700)
                out[out.lastIndex] = last.copy(text = last.text + " " + p.text)
            else out += p
        }
        return out
    }

    fun readInstruction(p: Part): String {
        val who = when (p.voice) {
            "anlatici" -> "anlatıcı DEDE olarak, sıcak ve canlı bir masal anlatıcısı tonuyla"
            "kral" -> "KRAL'ın repliği olarak: gür, ağır, otoriter bir tonla"
            "cocuk" -> "ÇOCUK'un repliği olarak: ince, hızlı, neşeli bir tonla"
            "kadin" -> "KADIN karakterin repliği olarak: yumuşak, tatlı bir tonla"
            "dev" -> "DEV/CANAVAR'ın repliği olarak: boğuk, kalın, korkutucu bir tonla"
            "cadi" -> "CADI'nın repliği olarak: cırlak, sinsi bir tonla"
            "yasli" -> "YAŞLI karakterin repliği olarak: titrek, bilge bir tonla"
            else -> "GENÇ karakterin repliği olarak: canlı bir tonla"
        }
        return "[Sistem: HİKÂYE OKUMA. Aşağıdaki metni $who, hiçbir şey eklemeden, atlamadan ve yorum yapmadan AYNEN seslendir. Sadece metni oku, sonra sus.]\n«${p.text}»"
    }
}
