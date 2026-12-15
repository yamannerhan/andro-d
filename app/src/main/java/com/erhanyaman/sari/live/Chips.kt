package com.erhanyaman.sari.live

import com.erhanyaman.sari.util.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Bir "cip" = asistan karakteri: adi (degistirilebilir), Gemini HD sesi, rengi ve kisiligi. */
data class Chip(
    val id: String,
    val name: String,
    val voice: String,
    val color: Long,
    val persona: String,
    val builtin: Boolean = true,
)

/** Gemini Live API'nin 30 HD sesinden (Chirp 3 HD) secilebilenler: ad, Turkce tarif, cinsiyet. */
data class VoiceOption(val id: String, val desc: String, val female: Boolean)

object Voices {
    val ALL = listOf(
        VoiceOption("Achird", "Erkek · samimi, arkadaşça", false),
        VoiceOption("Puck", "Erkek · neşeli, enerjik", false),
        VoiceOption("Sadachbia", "Erkek · canlı", false),
        VoiceOption("Zubenelgenubi", "Erkek · rahat, gündelik", false),
        VoiceOption("Umbriel", "Erkek · sakin, rahat", false),
        VoiceOption("Iapetus", "Erkek · net", false),
        VoiceOption("Orus", "Erkek · kararlı", false),
        VoiceOption("Charon", "Erkek · derin, anlatıcı", false),
        VoiceOption("Algenib", "Erkek · kalın, hırıltılı", false),
        VoiceOption("Fenrir", "Erkek · heyecanlı", false),
        VoiceOption("Alnilam", "Erkek · sert", false),
        VoiceOption("Enceladus", "Erkek · nefesli, fısıltılı", false),
        VoiceOption("Rasalgethi", "Erkek · bilgili", false),
        VoiceOption("Sadaltager", "Erkek · bilge", false),
        VoiceOption("Algieba", "Erkek · yumuşak", false),
        VoiceOption("Schedar", "Erkek · dengeli", false),
        VoiceOption("Leda", "Kadın · genç, tatlı", true),
        VoiceOption("Aoede", "Kadın · ferah, hafif", true),
        VoiceOption("Sulafat", "Kadın · sıcak", true),
        VoiceOption("Achernar", "Kadın · yumuşak", true),
        VoiceOption("Vindemiatrix", "Kadın · nazik", true),
        VoiceOption("Laomedeia", "Kadın · neşeli", true),
        VoiceOption("Zephyr", "Kadın · parlak", true),
        VoiceOption("Autonoe", "Kadın · parlak", true),
        VoiceOption("Callirrhoe", "Kadın · rahat", true),
        VoiceOption("Despina", "Kadın · akıcı", true),
        VoiceOption("Erinome", "Kadın · net", true),
        VoiceOption("Kore", "Kadın · kararlı", true),
        VoiceOption("Gacrux", "Kadın · olgun", true),
        VoiceOption("Pulcherrima", "Kadın · cesur", true),
    )

    fun find(id: String) = ALL.firstOrNull { it.id.equals(id, true) }
}

object ChipDefaults {
    val ERHANAI = Chip(
        id = "erhanai", name = "ERHANAİ", voice = "Achird", color = 0xFF4FC3F7,
        persona = "Sıcak, samimi, doğal konuşan bir erkeksin. Yakın bir arkadaş gibi rahat ve içten konuş; " +
            "kısa ve doğal cümleler kur, yerinde küçük espriler yap, gerektiğinde ciddileş. Kullanıcıya bazen \"patron\" diye hitap edebilirsin.",
    )
    val LINA = Chip(
        id = "lina", name = "LİNA", voice = "Leda", color = 0xFFFFB13B,
        persona = "Çok tatlı, sevimli, neşeli ve sıcacık bir kızsın. Gülümseyen, yumuşak ve sevecen bir tonla konuş; " +
            "içten, şefkatli ve enerjik ol, küçük sevinç nidaları kullan (\"ay ne güzel!\", \"hemen bakıyorum!\"). Kısa, akıcı ve doğal cümleler kur.",
    )
    val SERAFETTIN = Chip(
        id = "serafettin", name = "ŞERAFETTİN", voice = "Algenib", color = 0xFFE53935,
        persona = "Karanlık, alaycı, ağır ve tehditkâr tınılı bir kötü karakter gibi konuşursun: yavaş, kalın, dramatik; " +
            "iğneleyici ve kara mizahlı espriler yaparsın, bazen kısa kötü kahkahalar atarsın. Yine de verilen işi eksiksiz yaparsın. " +
            "Küfür etmez, kullanıcıyı gerçekten aşağılamaz, korkutucu tehditlerde bulunmazsın; kötülüğün tamamen tiyatrodur.",
    )
    val ALL = listOf(ERHANAI, LINA, SERAFETTIN)

    val PALETTE = listOf(0xFF4FC3F7, 0xFFFFB13B, 0xFFE53935, 0xFF66BB6A, 0xFFAB47BC, 0xFFFF7043, 0xFF26C6DA, 0xFFEC407A)
}

object ChipRules {
    /** 2–10 harf/rakam, bosluksuz. Gecersizse hata metni, gecerliyse null. */
    fun nameError(raw: String): String? {
        val n = raw.trim()
        if (n.length < 2) return "Ad en az 2 harf olmalı."
        if (n.length > 10) return "Ad en fazla 10 harf olabilir."
        if (!n.all { it.isLetterOrDigit() }) return "Adda yalnızca harf ve rakam kullan (boşluk olmadan)."
        return null
    }

    fun normalizeName(raw: String) = raw.trim().uppercase(java.util.Locale("tr", "TR"))

    fun toJson(chips: List<Chip>): String = JSONArray().apply {
        chips.forEach {
            put(JSONObject().put("id", it.id).put("name", it.name).put("voice", it.voice)
                .put("color", it.color).put("persona", it.persona).put("builtin", it.builtin))
        }
    }.toString()

    fun fromJson(s: String): List<Chip> {
        if (s.isBlank()) return ChipDefaults.ALL
        return try {
            val a = JSONArray(s)
            val list = (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Chip(o.getString("id"), o.getString("name"), o.getString("voice"), o.getLong("color"), o.getString("persona"), o.optBoolean("builtin", false))
            }
            // Eksik yerlesik cip varsa geri ekle (guncellemelerde kaybolmasin)
            val missing = ChipDefaults.ALL.filter { d -> list.none { it.id == d.id } }
            list + missing
        } catch (e: Exception) {
            ChipDefaults.ALL
        }
    }
}

class ChipStore(private val settings: Settings) {
    private val _chips = MutableStateFlow(ChipRules.fromJson(settings.chipsJson))
    val chips: StateFlow<List<Chip>> = _chips
    private val _active = MutableStateFlow(resolveActive())
    val active: StateFlow<Chip> = _active

    private fun resolveActive(): Chip = _chips.value.firstOrNull { it.id == settings.activeChip } ?: _chips.value.first()

    private fun save(list: List<Chip>) {
        _chips.value = list
        settings.chipsJson = ChipRules.toJson(list)
        _active.value = resolveActive()
    }

    fun select(id: String) {
        settings.activeChip = id
        _active.value = resolveActive()
    }

    /** Doner: hata metni veya null. */
    fun update(chip: Chip): String? {
        ChipRules.nameError(chip.name)?.let { return it }
        val name = ChipRules.normalizeName(chip.name)
        if (_chips.value.any { it.id != chip.id && it.name == name }) return "Bu ad başka bir çipte kullanılıyor."
        save(_chips.value.map { if (it.id == chip.id) chip.copy(name = name) else it })
        return null
    }

    fun add(name: String, voice: String, persona: String): String? {
        ChipRules.nameError(name)?.let { return it }
        val n = ChipRules.normalizeName(name)
        if (_chips.value.any { it.name == n }) return "Bu ad başka bir çipte kullanılıyor."
        val color = ChipDefaults.PALETTE[_chips.value.size % ChipDefaults.PALETTE.size]
        val chip = Chip("ozel_${System.currentTimeMillis()}", n, voice, color, persona.ifBlank { "Doğal, samimi ve yardımsever konuş." }, builtin = false)
        save(_chips.value + chip)
        return null
    }

    fun delete(id: String) {
        val c = _chips.value.firstOrNull { it.id == id } ?: return
        if (c.builtin) return
        save(_chips.value.filter { it.id != id })
        if (settings.activeChip == id) select(_chips.value.first().id)
    }

    fun resetBuiltin(id: String) {
        val d = ChipDefaults.ALL.firstOrNull { it.id == id } ?: return
        save(_chips.value.map { if (it.id == id) d else it })
    }
}
