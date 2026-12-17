package com.erhanyaman.sari.data

import com.erhanyaman.sari.SariApp
import org.json.JSONObject

/**
 * Kullanici profili (ilk kurulum sihirbazi) ve karakter bazli kisisellestirme formlari.
 * Hepsi Android Keystore ile sifrelenmis SecureStore'da tutulur ve kullanici tarafindan silinebilir.
 */
object Personal {
    const val PROFILE_KEY = "user_profile"
    fun formKey(chipId: String) = "form_$chipId"

    enum class Kind { TEXT, NUMBER, MULTILINE, CHOICE, CONSENT }

    data class Field(val key: String, val label: String, val kind: Kind = Kind.TEXT, val hint: String = "", val options: List<String> = emptyList(), val required: Boolean = false)

    data class Form(val chipId: String, val title: String, val intro: String, val fields: List<Field>, val sensitive: Boolean = false)

    val HITAP_OPTIONS = listOf("Adımla", "Abi", "Abla", "Hocam", "Kardeşim", "Efendim", "Özel")

    val PROFILE_FIELDS = listOf(
        Field("name", "Adın", required = true, hint = "Örn. Erhan"),
        Field("gender", "Cinsiyetin", Kind.CHOICE, options = listOf("Erkek", "Kadın", "Belirtmek istemiyorum"), required = true),
        Field("hitap", "Sana nasıl hitap edelim?", Kind.CHOICE, options = HITAP_OPTIONS, required = true),
        Field("hitapCustom", "Özel hitap (Özel seçtiysen)", hint = "Örn. Reis, Kaptan, Erhan Bey"),
        Field("age", "Yaşın", Kind.NUMBER),
        Field("height", "Boyun (cm)", Kind.NUMBER),
        Field("likes", "Tercihlerin / ilgi alanların", Kind.MULTILINE, hint = "Örn. futbol, tarih, kısa cevaplar"),
        Field("about", "Kendinden biraz bahset", Kind.MULTILINE, hint = "Mesleğin, ailen, hedeflerin…"),
    )

    /** Her karakter kendi hitabini ayrica sorar. */
    private fun hitapField(chipId: String) = Field("hitap", "Bu karakter sana nasıl hitap etsin?", Kind.CHOICE,
        options = (if (chipId == "cocuk") listOf("Otomatik (abi/abla/teyze/amca/nene/dede)") else listOf("Profildeki gibi")) + HITAP_OPTIONS)
    private val HITAP_CUSTOM = Field("hitapCustom", "Özel hitap (Özel seçtiysen)", hint = "Örn. Reis, Kaptan, Ablacım")

    private val BASE_FORMS = listOf(
        Form("erhan", "Seni Tanıyayım", "Günlük işlerinde nasıl yardım edeyim?", listOf(
            Field("routine", "Günlük rutinin / önemli işlerin", Kind.MULTILINE, hint = "Örn. sabah 7'de işe giderim"),
            Field("goal", "Bu dönemki hedefin", Kind.TEXT),
        )),
        Form("falci", "Fal Profilin", "Yorumlarımı sana göre yapayım.", listOf(
            Field("birth", "Doğum tarihin", Kind.TEXT, hint = "Örn. 12.05.1990"),
            Field("sign", "Burcun", Kind.CHOICE, options = listOf("Koç", "Boğa", "İkizler", "Yengeç", "Aslan", "Başak", "Terazi", "Akrep", "Yay", "Oğlak", "Kova", "Balık")),
            Field("topic", "En çok merak ettiğin konu", Kind.CHOICE, options = listOf("Aşk", "İş", "Para", "Sağlık", "Aile", "Genel")),
        )),
        Form("cocuk", "Oyun Arkadaşın", "Seninle ne oynayalım?", listOf(
            Field("games", "Sevdiğin oyunlar", Kind.MULTILINE, hint = "Örn. bilmece, kelime oyunu, saklambaç"),
            Field("forWho", "Kim oynayacak", Kind.CHOICE, options = listOf("Ben", "Çocuğum", "Ailece")),
        )),
        Form("teknoloji", "Teknoloji Profilin", "Sana uygun anlatayım.", listOf(
            Field("devices", "Cihazların", Kind.TEXT, hint = "Örn. Xiaomi telefon, Windows 11 PC"),
            Field("level", "Seviyen", Kind.CHOICE, options = listOf("Yeni başlıyorum", "Orta", "Yazılımcıyım")),
            Field("interest", "İlgi alanın", Kind.MULTILINE, hint = "Örn. Kotlin, oyun, ağ"),
        )),
        Form("deli", "Çılgın Tanışma", "Hahaha! Seni tanımam lazım, yoksa kafam karışır (zaten karışık)!", listOf(
            Field("nick", "Sana hangi lakapla seslenmemi istersin?", Kind.TEXT, hint = "Örn. Kaptan, Paşa, Bıdık"),
            Field("jokes", "Sevdiğin şaka türü", Kind.CHOICE, options = listOf("Fıkra", "Absürt", "Kelime oyunu", "Taklit", "Hepsi")),
            Field("sfx", "Ses efektleri", Kind.CHOICE, options = listOf("Bol bol!", "Arada bir", "Hiç")),
        )),
        Form("dayi", "Tanışalım Bakalım", "Hayırdır birader, kimsin sen? Anlat bakalım, tanıyalım seni!", listOf(
            Field("nick", "Sana nasıl lakap takayım?", Kind.TEXT, hint = "Örn. Yeğen, Birader, Şampiyon"),
            Field("tease", "Laf sokma dozu", Kind.CHOICE, options = listOf("Bol bol", "Arada bir", "Hafif")),
            Field("sfx", "Geğirme ve kahkaha efektleri", Kind.CHOICE, options = listOf("Bol bol!", "Arada bir", "Hiç")),
        )),
        Form("fm", "Müzik Zevkin", "Sana en sevdiğin frekansı bulayım! Müzik zevkini biraz anlat.", listOf(
            Field("genres", "Sevdiğin türler", Kind.MULTILINE, hint = "Örn. Türkçe pop, arabesk, rock, türkü"),
            Field("artists", "Sevdiğin sanatçılar", Kind.MULTILINE, required = false),
            Field("team", "Tuttuğun takım", Kind.TEXT, required = false, hint = "Maç skorları için"),
        )),
        Form("furkan", "İlişki Profilin", "Sana gerçekten yardımcı olabilmem için durumunu biraz anlat; bilgilerin şifreli kalır.", listOf(
            Field("status", "İlişki durumun", Kind.CHOICE, options = listOf("Bekâr", "Flört / yeni tanışma", "Sevgili", "Nişanlı", "Evli", "Ayrılık sonrası", "Karmaşık")),
            Field("goal", "Ne istiyorsun?", Kind.CHOICE, options = listOf("Birini bulmak", "İlişkimi güçlendirmek", "Sorunu çözmek", "Barışmak", "Unutmak", "Kendimi tanımak")),
            Field("story", "Kısaca durum", Kind.MULTILINE, hint = "Ne oluyor, seni ne düşündürüyor?"),
        ), sensitive = true),
        Form("uzman", "Danışmanlık Profilin", "En çok hangi konularda yardım istersin?", listOf(
            Field("topics", "Konular", Kind.MULTILINE, required = false),
            Field("style", "Cevap tarzı", Kind.CHOICE, options = listOf("Kısa ve net", "Detaylı ve maddeli")),
        )),
    )

    private val DOMAIN_FORMS = listOf(
        Form("sporcu", "Antrenman Profilin", "Sana uygun program hazırlayabilmem için ölçülerini ve hedefini yaz.", listOf(
            Field("weight", "Kilo (kg)", Kind.NUMBER, required = true), Field("age", "Yaş", Kind.NUMBER), Field("height", "Boy (cm)", Kind.NUMBER),
            Field("waist", "Bel (cm)", Kind.NUMBER), Field("arm", "Kol (cm)", Kind.NUMBER), Field("leg", "Bacak (cm)", Kind.NUMBER),
            Field("level", "Seviye", Kind.CHOICE, options = listOf("Yeni başlıyorum", "Orta", "İleri")),
            Field("goal", "Hedefin", Kind.CHOICE, options = listOf("Yağ yakmak", "Kas kazanmak", "Kondisyon", "Sağlıklı kalmak"), required = true),
            Field("note", "Sakatlık / not", Kind.MULTILINE),
        )),
        Form("diyetisyen", "Beslenme Profilin", "Beslenme düzenini bilirsem önerilerim sana uygun olur.", listOf(
            Field("pattern", "Beslenme düzenin", Kind.MULTILINE, hint = "Kaç öğün, ne sıklıkla, ne tür yemekler", required = true),
            Field("weight", "Şu anki kilo (kg)", Kind.NUMBER), Field("target", "Hedef kilo (kg)", Kind.NUMBER),
            Field("diet", "Beslenme tarzı", Kind.CHOICE, options = listOf("Her şey", "Vejetaryen", "Vegan", "Glütensiz", "Diğer")),
            Field("allergy", "Alerji / yiyemediklerin", Kind.MULTILINE),
        ), sensitive = true),
        Form("ogretmen", "Eğitim Profilin", "Sana uygun anlatmam için seviyeni ve hedefini öğreneyim.", listOf(
            Field("level", "Eğitim seviyesi", Kind.CHOICE, options = listOf("İlkokul", "Ortaokul", "Lise", "Üniversite", "Mezun / yetişkin"), required = true),
            Field("subjects", "Çalışmak istediğin dersler", Kind.MULTILINE),
            Field("goal", "Hedefin", Kind.TEXT, hint = "Örn. LGS, YKS, KPSS, genel kültür"),
        )),
        Form("doktor", "Sağlık Bilgilerin", "Genel sağlık bilgisi verirken dikkate alabilmem için. Ben doktorun yerini tutmam; acil durumda 112'yi ara.", listOf(
            Field("age", "Yaş", Kind.NUMBER), Field("sex", "Cinsiyet", Kind.CHOICE, options = listOf("Kadın", "Erkek", "Belirtmek istemiyorum")),
            Field("chronic", "Kronik rahatsızlıklar", Kind.MULTILINE), Field("meds", "Düzenli kullandığın ilaçlar", Kind.MULTILINE),
            Field("allergy", "Alerjiler", Kind.MULTILINE),
            Field("consent", "Bu bilgilerin cihazımda şifreli saklanmasına ve sağlık sorularımda dikkate alınmasına onay veriyorum.", Kind.CONSENT, required = true),
        ), sensitive = true),
        Form("lina", "Dil Öğrenme Profilin", "Hangi dili, hangi seviyede öğrenmek istediğini söyle.", listOf(
            Field("language", "Öğrenmek istediğin dil", Kind.CHOICE, options = listOf("İngilizce", "Almanca", "Arapça", "Fransızca", "İspanyolca", "Rusça", "Diğer"), required = true),
            Field("level", "Seviyen", Kind.CHOICE, options = listOf("A1 (başlangıç)", "A2", "B1", "B2", "C1+")),
            Field("goal", "Hedefin", Kind.TEXT, hint = "Örn. seyahat, iş, sınav"),
        )),
        Form("dede", "Hikâye Tercihlerin", "Sana nasıl hikâyeler anlatayım?", listOf(
            Field("topics", "Sevdiğin konular", Kind.MULTILINE, hint = "Örn. Osmanlı tarihi, köy hayatı, masallar"),
            Field("style", "Anlatım tarzı", Kind.CHOICE, options = listOf("Kısa ve öz", "Uzun ve detaylı", "Bölüm bölüm")),
            Field("forWho", "Kime anlatılacak", Kind.CHOICE, options = listOf("Bana", "Çocuklara", "Aileye")),
        )),
        Form("avukat", "Hukuki Konun", "Genel bilgilendirme için konunu kısaca yaz. Kesin işlem öncesi mutlaka bir avukata danış.", listOf(
            Field("area", "Konu", Kind.CHOICE, options = listOf("İş hukuku", "Kira", "Aile / boşanma", "Tüketici", "Miras", "Trafik", "Diğer"), required = true),
            Field("detail", "Kısa açıklama", Kind.MULTILINE),
        ), sensitive = true),
    )

    val FORMS: Map<String, Form> = (BASE_FORMS + DOMAIN_FORMS).associate { f ->
        f.chipId to f.copy(fields = listOf(hitapField(f.chipId), HITAP_CUSTOM) + f.fields)
    }

    // ---- saf yardimcilar (birim test edilir) ----

    fun missingRequired(form: List<Field>, values: Map<String, String>): Field? =
        form.firstOrNull { it.required && values[it.key].isNullOrBlank() }

    fun encode(values: Map<String, String>): String = JSONObject().apply { values.filterValues { it.isNotBlank() }.forEach { (k, v) -> put(k, v.trim()) } }.toString()

    fun decode(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching { val o = JSONObject(json); o.keys().asSequence().associateWith { o.optString(it) } }.getOrDefault(emptyMap())
    }

    fun addressOf(profile: Map<String, String>, fallback: String): String = hitapText(profile["hitap"], profile["hitapCustom"], profile, fallback) ?: (profile["name"]?.takeIf { it.isNotBlank() } ?: fallback)

    private fun hitapText(h: String?, custom: String?, profile: Map<String, String>, fallback: String): String? {
        val name = profile["name"]?.takeIf { it.isNotBlank() } ?: fallback
        return when (h) {
            "Abi" -> "$name abi"; "Abla" -> "$name abla"; "Hocam" -> "hocam"; "Kardeşim" -> "kardeşim"; "Efendim" -> "efendim"
            "Adımla" -> name
            "Özel" -> custom?.trim()?.takeIf { it.isNotBlank() }
            else -> null
        }
    }

    /** Yaramaz Cocuk icin yasa ve cinsiyete gore: abi/abla, amca/teyze, dede/nene. */
    fun childAddress(profile: Map<String, String>): String {
        val age = profile["age"]?.filter { it.isDigit() }?.toIntOrNull() ?: 25
        val woman = profile["gender"] == "Kadın"
        val man = profile["gender"] == "Erkek"
        return when {
            age >= 60 -> if (woman) "nene" else if (man) "dede" else "büyüğüm"
            age >= 35 -> if (woman) "teyze" else if (man) "amca" else "büyüğüm"
            else -> if (woman) "abla" else if (man) "abi" else "abi/abla"
        }
    }

    /** Karakterin kullanacagi hitap: karakter formu > (cocuk icin otomatik) > profil. */
    fun addressFor(profile: Map<String, String>, chipForm: Map<String, String>, chipId: String, fallback: String): String {
        hitapText(chipForm["hitap"], chipForm["hitapCustom"], profile, fallback)?.let { return it }
        if (chipId == "cocuk") {
            val base = childAddress(profile)
            val name = profile["name"]?.takeIf { it.isNotBlank() } ?: fallback
            return if (base.contains('/')) base else "$name $base"
        }
        return addressOf(profile, fallback)
    }

    fun describe(fields: List<Field>, values: Map<String, String>): String =
        fields.filter { it.kind != Kind.CONSENT }.mapNotNull { f -> values[f.key]?.takeIf { it.isNotBlank() }?.let { "${f.label}: $it" } }.joinToString("; ")

    // ---- uygulama ----

    fun profile(app: SariApp): Map<String, String> = decode(app.secure.get(PROFILE_KEY))
    fun saveProfile(app: SariApp, v: Map<String, String>) {
        app.secure.put(PROFILE_KEY, encode(v))
        v["name"]?.takeIf { it.isNotBlank() }?.let { app.settings.userName = it.trim() }
    }

    fun form(app: SariApp, chipId: String): Map<String, String> = decode(app.secure.get(formKey(chipId)))
    fun saveForm(app: SariApp, chipId: String, v: Map<String, String>) = app.secure.put(formKey(chipId), encode(v))
    fun formAsked(app: SariApp, chipId: String) = app.settings.raw.getBoolean("form_asked_$chipId", false)
    fun markFormAsked(app: SariApp, chipId: String) = app.settings.raw.edit().putBoolean("form_asked_$chipId", true).apply()
    fun deleteForm(app: SariApp, chipId: String) { app.secure.delete(formKey(chipId)); app.settings.raw.edit().remove("form_asked_$chipId").apply() }

    fun address(app: SariApp): String = addressOf(profile(app), app.settings.userName)
    fun address(app: SariApp, chipId: String): String = addressFor(profile(app), form(app, chipId), chipId, app.settings.userName)

    /** Karakterin sistem talimatina eklenen kisisel bilgi blogu. */
    fun promptBlock(app: SariApp, chipId: String): String = buildString {
        val p = profile(app)
        val pd = describe(PROFILE_FIELDS.filter { it.key != "hitap" && it.key != "hitapCustom" }, p)
        if (pd.isNotBlank()) appendLine("Kullanıcı hakkında (kendi verdiği bilgiler): $pd")
        val f = FORMS[chipId]
        if (f != null) {
            val v = form(app, chipId)
            if (f.fields.any { it.kind == Kind.CONSENT } && v["consent"] != "evet") return@buildString
            val d = describe(f.fields.filter { it.key != "hitap" && it.key != "hitapCustom" }, v)
            if (d.isNotBlank()) appendLine("Kullanıcının seninle paylaştığı ${f.title.lowercase()}: $d")
        }
        val pr = Progress.summary(Progress.list(app, chipId))
        if (pr.isNotBlank()) appendLine("Kullanıcının seninle olan İLERLEME kayıtları (tarihli; karşılaştırma yap, gelişimi takdir et):\n$pr")
        appendLine("İlerleme takibi: Kullanıcı ölçü, kilo, bitirdiği konu, dava aşaması gibi bir ilerleme söylerse 'ilerleme_kaydet' aracıyla kaydet; sorarsa 'ilerleme_oku' ile geçmişi getir ve geçen ayla karşılaştır.")
    }.trim()
}
