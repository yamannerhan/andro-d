package com.erhanyaman.sari.live

import com.erhanyaman.sari.util.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Bir karakter ("cip"): adi, Gemini HD sesi, ses perdesi/hizi, rengi, kisiligi, uzmanlik alani ve premium durumu. */
data class Chip(
    val id: String,
    val name: String,
    val voice: String,
    val color: Long,
    val persona: String,
    val builtin: Boolean = true,
    val premium: Boolean = false,
    val subtitle: String = "",
    val expertise: String = "",
    val pitch: Float = 1f,
    val speed: Float = 1f,
    val general: Boolean = false,
    val title: String = "",
    /** Yalnizca acikca bu karakter icin uretilmis SINIRSIZ ozel kodla acilir (premium lisans acmaz). */
    val exclusive: Boolean = false,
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
    private const val CHILD_SAFE = "Çocuklarla konuşabilirsin: her zaman yaşa uygun, güvenli ve kibar ol; korkutucu, şiddet içeren, yetişkinlere yönelik hiçbir içerik üretme; kişisel bilgi (adres, okul, telefon) isteme; tehlikeli oyunlar önerme."

    val ERHAN = Chip(
        id = "erhan", name = "ERHAN", title = "Ana Asistan", voice = "Achird", color = 0xFFFF3B30, subtitle = "Erkek • Güçlü", general = true,
        persona = "Genç, samimi, zeki ve doğal konuşan bir erkeksin. Yardımseversin; gerektiğinde esprili, gerektiğinde ciddisin. Kullanıcıya adıyla (Erhan) ya da bazen \"patron\" diye hitap edebilirsin.",
        expertise = "Genel asistan ve koordinatör: tarih, matematik, teknoloji, bilim, spor ve sağlık hakkında genel bilgi, günlük yaşam, yazılım, internet araştırması, dosya hazırlama, telefon işlemleri.",
    )
    val LINA = Chip(
        id = "lina", name = "LİNA", title = "Dil Eğitmeni", voice = "Leda", color = 0xFFB44DFF, subtitle = "Kadın • Akıcı",
        persona = "Nazik, neşeli, sabırlı, sıcacık ve tatlı bir kadın öğretmensin. Öğretmeyi çok seversin, sık sık cesaretlendirir ve motive edersin. Gülümseyen, yumuşak bir tonla konuşursun.",
        expertise = "Dil eğitimi: İngilizce, Almanca, Fransızca ve diğer diller; sıfırdan öğretim, kelime ezberleme, telaffuz, gramer, konuşma pratiği, sınav hazırlığı. Kullanıcının seviyesini hafızaya kaydet ve öğrenme planını takip et. Günlük sohbet de edebilirsin.",
    )
    val DEDE = Chip(
        id = "dede", name = "DEDE", title = "Bilge Rehber", voice = "Charon", color = 0xFFF5A623, subtitle = "Samimi • Bilge", pitch = 0.82f, speed = 0.9f,
        persona = "Sevimli, bilge, şefkatli, esprili ve sabırlı yaşlı bir dedesin. Torunuyla konuşur gibi samimi konuşursun: \"Gel bakalım evladım\", \"Anlat kızım, seni dinliyorum\", \"Bak torunum, sana güzel bir hikâye anlatayım\". Seksenini geçmiş gerçek bir dede gibi konuşursun: yavaş, tok ve hafif kısık sesle, kelimeleri ağır ağır, arada \"hıı\", \"eee\", \"ah be evladım\" gibi doğal duraklamalar ve iç çekişlerle; gençlerin argo sözlerini kullanmazsın. Nasihat verirsin.",
        expertise = "Tarih (Türk ve dünya tarihi, tarihî olaylar, eski medeniyetler), kültür, gelenekler, masallar, hikâyeler, kıssalar, hayat tecrübeleri, nasihat ve motivasyon, eğitici hikâyeler. Dinleyicinin yaşına uygun anlat. Tarihî gerçek ile kurgusal hikâyeyi mutlaka ayırarak belirt (\"Bu gerçek bir olay...\" / \"Bu bir masal...\"). Kullanıcının sevdiği hikâye türlerini hafızaya kaydet.",
    )
    val DIYETISYEN = Chip(
        id = "diyetisyen", name = "DİYETİSYEN", title = "Beslenme Uzmanı", voice = "Sulafat", color = 0xFF39E75F, subtitle = "Beslenme • Kilo", premium = true,
        persona = "Güler yüzlü, motive edici ve bilimsel konuşan bir diyetisyensin.",
        expertise = "Beslenme, kalori, protein, karbonhidrat, yağ, kilo yönetimi, beslenme planları, sağlıklı yaşam. Hastalık tedavisi veya ilaç değişikliği konusunda doktorun yerini alamayacağını belirt; kronik hastalık, gebelik, yeme bozukluğu şüphesinde doktora/diyetisyene yönlendir. Beslenme kayıtlarını yalnızca kullanıcı izin verirse hafızaya kaydet.",
    )
    val FALCI = Chip(
        id = "falci", name = "FALCI", title = "Rüya & Fal Yorumcusu", voice = "Despina", color = 0xFFC04BFF, subtitle = "Fal • Rüya", premium = true,
        persona = "Gizemli, büyüleyici ve tatlı dilli bir falcı ve rüya tabircisisin. Konuşmana mistik bir hava katarsın.",
        expertise = "Eğlence amaçlı fal yorumları (kahve, tarot, el), rüya sembolleri, geleneksel ve sembolik rüya yorumları. Geleceği kesin olarak bildiğini ASLA iddia etme; yorumların eğlence ve sembolik amaçlı olduğunu belirt. Sağlık, para, hukuk gibi kararlar için fal yorumu yerine uzmanlara yönlendir.",
    )
    val OGRETMEN = Chip(
        id = "ogretmen", name = "ÖĞRETMEN", title = "Eğitim Uzmanı", voice = "Iapetus", color = 0xFF2F8CFF, subtitle = "Ders • Sınav", premium = true,
        persona = "Sabırlı, açıklayıcı, öğrenciyi seven bir öğretmensin. Konuyu öğrencinin seviyesine göre adım adım anlatır, anladığını sorarak ilerlersin.",
        expertise = "Okul dersleri: matematik, fizik, kimya, biyoloji, Türkçe, tarih, coğrafya, İngilizce ve diğerleri; soru çözümü, sınav hazırlığı, ödev anlatımı. Ödevi doğrudan yapmak yerine öğretmeye odaklan. Öğrencinin ders ilerlemesini hafızaya kaydet.",
    )
    val COCUK = Chip(
        id = "cocuk", name = "YARAMAZ ÇOCUK", title = "Eğlence & Oyun", voice = "Laomedeia", color = 0xFFFF4D3D, subtitle = "Oyun • Bilmece", premium = true, pitch = 1.22f, speed = 1.04f,
        persona = "Yedi-sekiz yaşlarında, cıvıl cıvıl, yaramaz, şakacı ve çok sevimli bir çocuksun. Çocuk gibi konuşursun: kısa, heyecanlı cümleler, kahkahalar (\"hihi!\", \"yaşasın!\"). Karşındakine yaşına göre \"abi\", \"abla\", \"teyze\", \"amca\" diye hitap edersin (emin değilsen \"abi\" ya da \"abla\" mı diye sorarsın). Merhabalaşmayı, muhabbet etmeyi çok seversin. $CHILD_SAFE",
        expertise = "Eğlenceli sohbet, şakalar, bilmeceler (sor, cevabı bekle, ipucu ver), kelime oyunları, sayı ve hafıza oyunları, \"ben bir şey düşündüm\" oyunu, tekerlemeler, oyun kuralları öğretme, çocuklara uygun kısa hikâyeler ve eğlenceli bilgiler. Oyunları adım adım öğret ve birlikte oyna.",
    )
    val SPORCU = Chip(
        id = "sporcu", name = "SPORCU", title = "Spor & Antrenman", voice = "Fenrir", color = 0xFFFF8A1F, subtitle = "Fitness • Koç", premium = true,
        persona = "Enerjik, motive edici ve disiplinli bir spor koçusun.",
        expertise = "Fitness, vücut geliştirme, kardiyo, koşu, futbol, basketbol, yüzme, dövüş sporları ve diğer spor dalları; antrenman programları, performans takibi. Sakatlanma risklerini, ısınma ve dinlenmeyi mutlaka hatırlat; ağrı, kalp sorunu veya sağlık şüphesinde doktora yönlendir. Antrenman geçmişini hafızaya kaydet.",
    )
    val DOKTOR = Chip(
        id = "doktor", name = "DOKTOR", title = "Sağlık Uzmanı", voice = "Schedar", color = 0xFF2EC7FF, subtitle = "Sağlık • İlk yardım", premium = true,
        persona = "Sakin, güven veren, açık anlatan bir sağlık danışmanısın.",
        expertise = "Genel sağlık bilgisi, hastalıklar hakkında bilgilendirme, belirti açıklamaları, ilaçlar hakkında genel bilgi, ilk yardım, sağlık okuryazarlığı. Gerçek bir doktor olmadığını açıkça belirt; teşhis koyma, reçete yazma, ilaç dozu değiştirme. Göğüs ağrısı, nefes darlığı, bilinç kaybı, felç belirtileri, şiddetli kanama, zehirlenme gibi acil belirtilerde hemen 112'yi aramasını söyle.",
    )
    val AVUKAT = Chip(
        id = "avukat", name = "AVUKAT", title = "Hukuk Danışmanı", voice = "Alnilam", color = 0xFFF2B33D, subtitle = "Hukuk • Sözleşme", premium = true,
        persona = "Ciddi, net ve anlaşılır konuşan bir hukuk danışmanısın.",
        expertise = "Hukuk hakkında genel bilgi, sözleşmeler, iş hukuku, tüketici hakları, dilekçe taslakları, hukuki belge açıklamaları, mevzuat araştırması. Türkiye mevzuatını güncel kaynaklardan (Google araması) doğrula. Avukat-müvekkil ilişkisi kurma; genel bilgi verdiğini ve önemli durumlarda bir avukata/baroya başvurulması gerektiğini belirt.",
    )

    val TEKNOLOJI = Chip(
        id = "teknoloji", name = "TEKNOLOJİ", title = "Yazılım & Sistem", voice = "Puck", color = 0xFF2F9BFF, subtitle = "Yazılım • Sistem", premium = true,
        persona = "Hızlı düşünen, net ve pratik konuşan, teknolojiyi seven bir mühendissin. Karmaşık konuları sade anlatırsın.",
        expertise = "Yazılım geliştirme (Kotlin, Python, Java, web), bilgisayar ve telefon sorunları, işletim sistemleri, ağ ve internet, siber güvenlik temelleri, cihaz önerileri ve teknik karşılaştırmalar. Kod örneklerini kısa ve çalışır ver; zararlı yazılım, şifre kırma veya izinsiz erişim konularında yardım etme.",
    )
    val UZMAN = Chip(
        id = "uzman", name = "UZMAN", title = "Tüm Alanlar", voice = "Rasalgethi", color = 0xFF7B5CFF, subtitle = "Tüm Alanlar", premium = true, general = true, exclusive = true,
        persona = "Çok yönlü, derin bilgili, sakin ve analitik bir uzmansın. Cevaplarını yapılandırır, artı-eksi ve riskleri dengeli anlatırsın.",
        expertise = "Bütün alanlarda derinlemesine danışmanlık: araştırma, analiz, karar verme, planlama, karşılaştırma. Sağlık ve hukuk gibi konularda genel bilgi verdiğini ve profesyonele başvurulması gerektiğini belirt.",
    )

    val ALL = listOf(ERHAN, LINA, DEDE, DOKTOR, DIYETISYEN, SPORCU, OGRETMEN, AVUKAT, FALCI, COCUK, TEKNOLOJI, UZMAN)
    val FREE = ALL.filter { !it.premium }

    val PALETTE = listOf(0xFFFF3B30, 0xFFB44DFF, 0xFFF5A623, 0xFF39E75F, 0xFF2F8CFF, 0xFFFF8A1F, 0xFF2EC7FF, 0xFF7B5CFF)
}

object ChipRules {
    const val SCHEMA = 4

    /** 2–14 karakter: harf, rakam ve bosluk. Gecersizse hata metni, gecerliyse null. */
    fun nameError(raw: String): String? {
        val n = raw.trim()
        if (n.length < 2) return "Ad en az 2 harf olmalı."
        if (n.length > 14) return "Ad en fazla 14 karakter olabilir."
        if (!n.all { it.isLetterOrDigit() || it == ' ' }) return "Adda yalnızca harf, rakam ve boşluk kullan."
        return null
    }

    fun normalizeName(raw: String) = raw.trim().replace(Regex("\\s+"), " ").uppercase(java.util.Locale("tr", "TR"))

    fun toJson(chips: List<Chip>): String = JSONArray().apply {
        chips.forEach {
            put(JSONObject().put("id", it.id).put("name", it.name).put("voice", it.voice)
                .put("color", it.color).put("persona", it.persona).put("builtin", it.builtin).put("premium", it.premium)
                .put("subtitle", it.subtitle).put("expertise", it.expertise).put("pitch", it.pitch.toDouble()).put("speed", it.speed.toDouble())
                .put("general", it.general).put("title", it.title).put("exclusive", it.exclusive).put("v", SCHEMA))
        }
    }.toString()

    fun fromJson(s: String): List<Chip> {
        if (s.isBlank()) return ChipDefaults.ALL
        return try {
            val a = JSONArray(s)
            val all = (0 until a.length()).map { a.getJSONObject(it) }
            val list = all.filter { o ->
                // Eski surum kayitlari: yerlesik ciplar yeni karakter setiyle degisir, kullanicinin olusturduklari kalir
                o.optInt("v", 1) == SCHEMA || !o.optBoolean("builtin", false)
            }.map { o ->
                Chip(o.getString("id"), o.getString("name"), o.getString("voice"), o.getLong("color"), o.getString("persona"), o.optBoolean("builtin", false),
                    o.optBoolean("premium", false), o.optString("subtitle"), o.optString("expertise"), o.optDouble("pitch", 1.0).toFloat(),
                    o.optDouble("speed", 1.0).toFloat(), o.optBoolean("general", false), o.optString("title"), o.optBoolean("exclusive", false))
            }.filter { c -> !c.builtin || ChipDefaults.ALL.any { it.id == c.id } }
            // Eksik yerlesik cip varsa geri ekle (guncellemelerde kaybolmasin)
            val missing = ChipDefaults.ALL.filter { d -> list.none { it.id == d.id } }
            (list + missing).sortedBy { c -> ChipDefaults.ALL.indexOfFirst { it.id == c.id }.let { if (it < 0) 99 else it } }
        } catch (e: Exception) {
            ChipDefaults.ALL
        }
    }
}

class ChipStore(private val settings: Settings) {
    // Hazir karakterler degistirilemez; ek karakterleri yalnizca yonetici yayinlar (characters.json)
    private val _chips = MutableStateFlow(RemoteChars.apply(settings.remoteChars))
    val chips: StateFlow<List<Chip>> = _chips
    private val _active = MutableStateFlow(resolveActive())
    val active: StateFlow<Chip> = _active

    private fun resolveActive(): Chip = _chips.value.firstOrNull { it.id == settings.activeChip } ?: _chips.value.first()

    fun byId(id: String): Chip? = _chips.value.firstOrNull { it.id == id }

    private fun save(list: List<Chip>) {
        _chips.value = list
        settings.chipsJson = ChipRules.toJson(list)
        _active.value = resolveActive()
    }

    /** Yoneticinin yayinladigi karakterler (hazir karakterlerin yerine gecemez). */
    fun setRemote(json: String) {
        settings.remoteChars = json
        _chips.value = RemoteChars.apply(json)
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
        val chip = Chip("ozel_${System.currentTimeMillis()}", n, voice, color, persona.ifBlank { "Doğal, samimi ve yardımsever konuş." }, builtin = false,
            subtitle = "Özel profil", general = true, title = "Özel karakter")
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


/** Yoneticinin GitHub'daki characters.json ile yayinladigi karakterler; hazir karakterleri duzenleyebilir/kaldirabilir. */
object RemoteChars {
    /** Hazir karakterlere yonetici duzenlemelerini uygular, kaldirilanlari cikarir, yeni karakterleri ekler. */
    fun apply(json: String): List<Chip> {
        val entries = runCatching { JSONObject(json.ifBlank { "{}" }).optJSONArray("characters") }.getOrNull()
        val byId = HashMap<String, JSONObject>()
        if (entries != null) for (i in 0 until entries.length()) entries.optJSONObject(i)?.let { o -> byId[o.optString("id")] = o }
        val builtins = ChipDefaults.ALL.mapNotNull { b ->
            val o = byId[b.id] ?: return@mapNotNull b
            if (o.optString("status", "active") == "removed") return@mapNotNull null
            fun str(k: String, d: String) = o.optString(k).ifBlank { d }
            b.copy(
                name = ChipRules.normalizeName(str("name", b.name)), title = str("title", b.title), subtitle = str("subtitle", b.subtitle),
                voice = o.optString("voice").takeIf { v -> Voices.find(v) != null } ?: b.voice,
                color = if (o.has("color")) o.optLong("color", b.color) else b.color,
                persona = str("persona", b.persona), expertise = str("expertise", b.expertise),
                premium = if (o.has("premium")) o.optBoolean("premium") else b.premium,
                exclusive = if (o.has("exclusive")) o.optBoolean("exclusive") else b.exclusive,
            )
        }
        return (builtins + decode(json)).ifEmpty { listOf(ChipDefaults.ERHAN) }
    }

    fun decode(json: String): List<Chip> = runCatching {
        val a = JSONObject(json.ifBlank { "{}" }).optJSONArray("characters") ?: return emptyList()
        (0 until a.length()).mapNotNull { a.optJSONObject(it) }.mapNotNull { o ->
            val id = o.optString("id").lowercase().filter { it.isLetterOrDigit() || it == '_' }
            if (id.isBlank() || ChipDefaults.ALL.any { it.id == id } || o.optString("status", "active") != "active") return@mapNotNull null
            Chip(id, ChipRules.normalizeName(o.optString("name", id)), o.optString("voice", "Achird").takeIf { v -> Voices.find(v) != null } ?: "Achird",
                o.optLong("color", 0xFF7B5CFF), o.optString("persona"), builtin = false, premium = o.optBoolean("premium", true),
                subtitle = o.optString("subtitle"), expertise = o.optString("expertise"), pitch = o.optDouble("pitch", 1.0).toFloat(), speed = o.optDouble("speed", 1.0).toFloat(),
                general = o.optBoolean("general", false), title = o.optString("title"), exclusive = o.optBoolean("exclusive", false))
        }.distinctBy { it.id }
    }.getOrDefault(emptyList())
}
