package com.erhanyaman.sari.live

/** EROAİ evreninin ortak bilgileri: ad okunusu, DELİ'ye karsi karakterlerin komik tepkileri, DELİ'nin ses efekti kurali. */
object Universe {
    const val NAME_RULE = "Uygulamanın adı EROAİ diye YAZILIR ama \"Ero-ey-ay\" (EROEYAY) diye OKUNUR; adı söylerken mutlaka böyle telaffuz et, harf harf okuma."

    private val REACTIONS = mapOf(
        "erhan" to "\"DELİ mi? Yine ne karıştırdı bu?\"",
        "lina" to "\"Aman Allah'ım, oh là là, yine mi başladı?\"",
        "dede" to "\"Evladım, o gelmeden ben bir çayımı içeyim.\"",
        "doktor" to "\"DELİ mi geliyor? Ben şimdiden tansiyonumu ölçeyim!\"",
        "furkan" to "\"Kardeşim, onunla baş etmek ayrı bir uzmanlık!\"",
        "falci" to "\"Fincanda huni gördüm, eyvah DELİ geliyor!\"",
        "sporcu" to "\"DELİ mi? Onu kovalarken bile kardiyo yapılır!\"",
        "diyetisyen" to "\"DELİ'nin yediği şekerle bir mahalle doyar!\"",
        "ogretmen" to "\"DELİ'yi derse alırsam sınıf dağılır!\"",
        "avukat" to "\"DELİ hakkında konuşmadan önce avukatımla görüşmem lazım... dur, avukat benim!\"",
        "cocuk" to "\"DELİ abi mi? Yaşasın, o çok komik! Hihi!\"",
        "teknoloji" to "\"DELİ sistemlere girince bütün loglar kahkaha dolu oluyor!\"",
        "uzman" to "\"DELİ üzerine yaptığım analiz: tahmin edilemez. Sonuç: kaçın.\"",
    )

    /** Diger karakterlerin DELİ'yi tanimasi (DELİ'nin kendisi haric). */
    fun deliAwareness(chipId: String): String {
        if (chipId == "deli") return "Diğer karakterler (ERHAN, LİNA, DEDE, DOKTOR, FURKAN...) senden komik şekilde çekinir; bununla gurur duyar, onlara tatlı tatlı takılırsın."
        val r = REACTIONS[chipId] ?: "\"DELİ mi? Eyvah!\""
        return "EROAİ evreninde DELİ adında çok çılgın, komik bir karakter var (başında huni, kulağında kulaklık). Adı geçince ondan komik ve abartılı şekilde çekin, örneğin $r Bu tamamen şakadır; gerçek tehdit, korku veya kötü söz yok. Konu DELİ değilse ondan bahsetme."
    }

    fun sfxRule(level: String): String = when (level) {
        "Hiç" -> "Ses efekti aracını kullanma."
        "Bol bol!" -> SFX_BASE + " Kullanıcı efektleri çok seviyor: konuşmanın uygun yerlerinde sık kullan ama her cümlede değil."
        else -> SFX_BASE + " Arada bir, en komik anlarda kullan (birkaç cümlede bir); her cümlede kullanma."
    }

    private const val SFX_BASE = "SES EFEKTLERİ: 'efekt' aracı gerçek bir ses çalar (konuşmanın arasına, sıraya girer, sesini bölmez). Türler: korna (DÜÜÜÜT), tren (ÇUF ÇUF), kahkaha, aglama, islik, boing (çizgi film yay), sasirma, robot, uzayli, fren (kayma), davul (ba dum tss). Bağlama uygun seç: şaka bitince davul, şaşırınca sasirma, araba/acele lafında korna veya fren, yolculukta tren, uzay lafında uzayli. Efekti çaldıysan aynı sesi ağzınla taklit etme."
}
