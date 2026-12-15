package com.erhanyaman.sari.live

import com.erhanyaman.sari.command.TurkishText

/** Sesli karakter degistirme: "Dede'ye geç", "LİNA'yı tak", "doktoru çağır", "yaramaz çocuğu aç". */
object Switcher {
    private val VERBS = setOf("gec", "gecelim", "gecer", "gecsene", "gecis", "tak", "takalim", "takar", "degistir", "degis", "cagir", "cagiralim", "gel", "gelsin",
        "baglan", "baglanalim", "ac", "acar", "acalim", "acsana", "konusmak", "konusayim", "konusalim")

    fun match(text: String, chips: List<Chip>, current: String): Chip? {
        val n = TurkishText.normalize(text)
        val words = n.split(' ').filter { it.isNotBlank() }
        if (words.none { w -> VERBS.any { w == it || (it.length >= 4 && w.startsWith(it)) } }) return null
        val hits = chips.filter { c ->
            val keys = TurkishText.normalize(c.name).split(' ').filter { it.length >= 3 } + TurkishText.normalize(c.id)
            keys.any { k -> words.any { w -> w == k || (w.startsWith(k) && w.length - k.length <= 4) } }
        }
        val c = hits.singleOrNull() ?: hits.firstOrNull { it.id != current && hits.size == 2 && hits.any { h -> h.id == current } }
        return c?.takeIf { it.id != current }
    }
}


/** Calan muzik/video icin aninda sesli komut: "durdur", "devam et", "sonraki", "sesi kis". */
object MediaIntent {
    fun match(text: String): String? {
        val n = TurkishText.normalize(text).replace(Regex("\\b(muzigi|muzik|videoyu|video|sarkiyi|sarki|sunu|bunu|lutfen|hemen)\\b"), " ").trim().replace(Regex("\\s+"), " ")
        if (n.split(' ').size > 3) return null
        return when (n) {
            "dur", "durdur", "duraklat", "sus", "kapat", "stop", "beklet" -> "duraklat"
            "devam", "devam et", "oynat", "baslat", "ac", "cal" -> "oynat"
            "sonraki", "gec", "atla", "siradaki" -> "sonraki"
            "onceki", "geri" -> "onceki"
            "sesi ac", "sesi artir", "yukselt" -> "ses_ac"
            "sesi kis", "sesi azalt", "kis" -> "ses_kis"
            else -> null
        }
    }
}
