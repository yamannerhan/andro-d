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

    val PROFILE_FIELDS = listOf(
        Field("name", "Adın", required = true, hint = "Örn. Erhan"),
        Field("hitap", "Sana nasıl hitap edelim?", Kind.CHOICE, options = listOf("Adımla", "Abi", "Abla", "Hocam", "Kardeşim", "Efendim"), required = true),
        Field("age", "Yaşın", Kind.NUMBER),
        Field("height", "Boyun (cm)", Kind.NUMBER),
        Field("likes", "Tercihlerin / ilgi alanların", Kind.MULTILINE, hint = "Örn. futbol, tarih, kısa cevaplar"),
        Field("about", "Kendinden biraz bahset", Kind.MULTILINE, hint = "Mesleğin, ailen, hedeflerin…"),
    )

    val FORMS: Map<String, Form> = listOf(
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
    ).associateBy { it.chipId }

    // ---- saf yardimcilar (birim test edilir) ----

    fun missingRequired(form: List<Field>, values: Map<String, String>): Field? =
        form.firstOrNull { it.required && values[it.key].isNullOrBlank() }

    fun encode(values: Map<String, String>): String = JSONObject().apply { values.filterValues { it.isNotBlank() }.forEach { (k, v) -> put(k, v.trim()) } }.toString()

    fun decode(json: String?): Map<String, String> {
        if (json.isNullOrBlank()) return emptyMap()
        return runCatching { val o = JSONObject(json); o.keys().asSequence().associateWith { o.optString(it) } }.getOrDefault(emptyMap())
    }

    fun addressOf(profile: Map<String, String>, fallback: String): String {
        val name = profile["name"]?.takeIf { it.isNotBlank() } ?: fallback
        return when (profile["hitap"]) {
            "Abi" -> "$name abi"; "Abla" -> "$name abla"; "Hocam" -> "hocam"; "Kardeşim" -> "kardeşim"; "Efendim" -> "efendim"
            else -> name
        }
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

    /** Karakterin sistem talimatina eklenen kisisel bilgi blogu. */
    fun promptBlock(app: SariApp, chipId: String): String = buildString {
        val p = profile(app)
        val pd = describe(PROFILE_FIELDS.filter { it.key != "hitap" }, p)
        if (pd.isNotBlank()) appendLine("Kullanıcı hakkında (kendi verdiği bilgiler): $pd")
        val f = FORMS[chipId]
        if (f != null) {
            val v = form(app, chipId)
            if (f.fields.any { it.kind == Kind.CONSENT } && v["consent"] != "evet") return@buildString
            val d = describe(f.fields, v)
            if (d.isNotBlank()) appendLine("Kullanıcının seninle paylaştığı ${f.title.lowercase()}: $d")
        }
    }.trim()
}
