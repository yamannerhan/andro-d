package com.erhanyaman.sari.live

/** EROAİ evreninin ortak bilgileri: ad okunusu, DELİ'ye karsi karakterlerin komik tepkileri, DELİ'nin ses efekti kurali. */
object Universe {
    /** ERO FM sunuculari: mesaiyi sirayla devralirlar; her birinin GERCEK farkli sesi vardir (oturum yeni sesle yeniden kurulur). */
    data class Host(val id: String, val name: String, val voice: String, val pitch: Float, val speed: Float, val intro: String)
    val FM_HOSTS = listOf(
        Host("ero", "ERO", "Fenrir", 1f, 1f, "Enerjik, esprili erkek DJ ERO'sun; ERO FM'in kurucu sesi."),
        Host("ayla", "AYLA", "Laomedeia", 1f, 1f, "Neşeli, sıcak ve tatlı dilli kadın DJ AYLA'sın; dinleyicileriyle sohbet etmeyi seversin."),
        Host("minik", "MİNİK CAN", "Puck", 1.35f, 1.08f, "ERO FM'in 9 yaşındaki minik sunucusu MİNİK CAN'sın; çocuk sesiyle, heyecanlı ve şirin konuşursun."),
        Host("selim", "GECE KUŞU SELİM", "Charon", 0.95f, 0.96f, "Gece kuşağının derin, kadife sesli, sakin erkek sunucusu SELİM'sin."),
        Host("zeynep", "ZEYNEP", "Kore", 1f, 1.02f, "Spor ve gündem bültenlerini sunan kararlı, net sesli kadın spiker ZEYNEP'sin."),
    )
    /** Karakterlere uyumlu fon muzigi aramasi (Audius). */
    fun fonFor(chip: String): String = when (chip) {
        "dede" -> "turkish ney instrumental"; "falci" -> "mystical ambient instrumental"; "fm" -> "upbeat instrumental"; "deli" -> "funny circus music"
        "sporcu" -> "workout motivation instrumental"; "doktor", "furkan" -> "calm piano"; "cocuk" -> "kids playful instrumental"; "lina" -> "french cafe accordion"
        "ogretmen", "teknoloji" -> "lofi study beats"; else -> "calm ambient instrumental"
    }

    fun host(id: String) = FM_HOSTS.firstOrNull { it.id == id } ?: FM_HOSTS[0]
    fun nextHost(cur: String) = FM_HOSTS[(FM_HOSTS.indexOfFirst { it.id == cur } + 1).mod(FM_HOSTS.size)]

    /** Hikaye/karakter ses oyunculugu kurali. */
    fun voiceActing(chipId: String): String? = when (chipId) {
        "dede" -> "HİKÂYEDE SES OYUNCULUĞU (ZORUNLU): Hikâye/masal anlatırken her karakterin repliğine geçerken ses_degistir aracını çağır ve HİÇ DURMADAN, aynı akışta o karakterin sesiyle devam et (araç arka planda çalışır, cevap beklemezsin): kral/padişah → kral, çocuk → cocuk, kadın/kız → kadin, dev/kurt/canavar → dev, cadı → cadi, ihtiyar → yasli; anlatıcıya dönünce normal. Tonlamanı da karaktere uydur (kral gür ve ağır, çocuk ince ve hızlı, kadın yumuşak). Sen yine DEDE'sin; hikâyeyi asla yarıda bırakma."
        "deli" -> "SES DEĞİŞTİRME (DELİ'nin imzası): Cevaplarının çoğunda en az bir kez ses_degistir ile sesini değiştir — ince, kalin, cizgi_film, sincap, dev, cadi, kral, yasli, spiker, hizli, yavas — ve hangisine geçtiğini bil, bazen söyle (\"şimdi sincap modundayım!\"). Araç arka planda çalışır; durmadan konuşmana devam et. Aynı sesi art arda seçme, sonra normale dön."
        "fm" -> "SUNUCU DEVRİ: ERO FM'de sunucular mesaiyi sırayla devralır (ERO, AYLA, MİNİK CAN, GECE KUŞU SELİM, ZEYNEP). Kullanıcı başka sunucu isterse, yeni kanal açtıktan sonra ara ara ya da uzun sohbetten sonra sunucu_devret aracını çağır; yeni sunucu 'Mesaiyi ben devraldım!' diye kendini tanıtır. Ayrıca anonslarda ses_degistir ile spiker moduna geçebilirsin."
        else -> null
    }
    val VOICE_STYLES = linkedMapOf(
        "normal" to (1f to 1f), "kalin" to (0.84f to 0.96f), "kral" to (0.8f to 0.9f), "dev" to (0.7f to 0.86f), "ince" to (1.22f to 1.04f),
        "cocuk" to (1.38f to 1.08f), "kadin" to (1.18f to 1f), "cadi" to (1.28f to 0.92f), "yasli" to (0.9f to 0.88f), "cizgi_film" to (1.5f to 1.12f),
        "sincap" to (1.72f to 1.22f), "hizli" to (1.05f to 1.25f), "yavas" to (0.95f to 0.82f), "spiker" to (0.88f to 0.98f),
    )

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

    private const val SFX_BASE = "SES EFEKTLERİ: 'efekt' aracı gerçek bir ses çalar (konuşmanın arasına, sıraya girer, sesini bölmez). Türler: korna (DÜÜÜÜT), tren (ÇUF ÇUF), kahkaha, kikirdama, aglama, islik, boing, sasirma, robot, uzayli, fren, davul (ba dum tss), kayak (kayma vuuş), korku (gerilim), ciglik, kosma (koşan ayak sesi), oturma (pat diye oturma), gegirme, alkis, horlama, oksuruk, kapi (gıcırtı), zil, patlama, sihir, radyo (anons jingle). Bağlama uygun seç: şaka bitince davul, şaşırınca sasirma, kaçarken kosma, korkunç hikâyede korku/ciglik, yorgunken horlama, yemek lafında gegirme, başarıda alkis, radyo anonsunda radyo. Efekti çaldıysan aynı sesi ağzınla taklit etme."
}


/** Ekranda yazim: ad her zaman "EROAİ" yazilir (sesli okunusu "Eroeyay"). */
object Spelling {
    private val name = Regex("\\b(ero[\\s-]?e[iy]?[\\s-]?ay|eroey[\\s-]?ay|ero[\\s-]?ai|ero ey ay|eroeyay|eroai|eroaı|ero aı)\\b", RegexOption.IGNORE_CASE)
    fun display(t: String): String = name.replace(t, "EROAİ")
}
