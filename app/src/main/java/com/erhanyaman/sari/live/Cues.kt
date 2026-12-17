package com.erhanyaman.sari.live

import com.erhanyaman.sari.command.TurkishText

/**
 * Karakterin soyledigi metindeki duygu ipuclari (kahkaha, aglama, laf sokma, gegirme, osurma) ->
 * yoneticinin o duyguya yukledigi ses; yoksa uygulamanin kendi efekti. Model araci cagirmasa da efekt calar.
 */
object Cues {
    data class Cue(val moods: List<String>, val labels: List<String>, val synth: String)

    private val RULES = listOf(
        Regex("(ha){3,}|(hı){3,}|(hi){3,}|uhaha|kahkaha|gülüyorum|hahah") to Cue(listOf("gulme", "sevinc", "komedi"), listOf("gul", "kahkaha", "gulus"), "kahkaha"),
        Regex("(uhu){2,}|ağlıyorum|ağlayacağım|hüngür") to Cue(listOf("aglama", "huzun"), listOf("agla", "aglama"), "aglama"),
        Regex("öğk|geğir|gegir|öööğ") to Cue(listOf("gegirme"), listOf("gegir"), "gegirme"),
        Regex("osur|pırt|pırrt") to Cue(listOf("osurma"), listOf("osur"), "osurma"),
        Regex("yok ya+\\b|yok artık|yuh( artık)?\\b|allah allah") to Cue(listOf("sasirma", "saskinlik", "komedi"), listOf("yok ya", "yokya", "sasir"), "sasirma"),
        Regex("\\bulan\\b|lan oğlum|kafayı mı ye|sabrımı zorlama|hadi oradan|yürü git") to Cue(listOf("laf sokma", "kizgin", "komedi"), listOf("lan", "laf", "konusma"), ""),
    )

    fun find(text: String): Cue? {
        val low = text.lowercase(java.util.Locale("tr"))
        return RULES.firstOrNull { it.first.containsMatchIn(low) }?.second
    }

    private fun norm(s: String) = TurkishText.normalize(s)

    /** Ipucuna uyan yuklenmis ses (once duygu etiketi, sonra dosya adi). */
    fun <T> pick(cue: Cue, items: List<T>, mood: (T) -> String, label: (T) -> String, recent: Set<String>, id: (T) -> String): T? {
        val byMood = items.filter { i -> norm(mood(i)).let { m -> m.isNotBlank() && cue.moods.any { m.contains(it) } } }
        val byLabel = items.filter { i -> norm(label(i)).let { l -> cue.labels.any { l.contains(it) } } }
        val pool = (byMood + byLabel).distinct()
        return pool.filter { id(it) !in recent }.ifEmpty { pool }.randomOrNull()
    }
}
