package com.erhanyaman.sari.live

import com.erhanyaman.sari.command.TurkishText

/** Uzun anlatim kurallari: hikaye/masal/ders yarida kesilmeden, gerekirse parca parca otomatik devam eder. */
object Narration {
    const val MARK = "devam ediyorum"
    const val CONTINUE = "[Sistem: Kaldığın yerden, önceki kısmı tekrar etmeden anlatmaya devam et. Karakterlerin konuşmalarını sesinle canlandırmayı ve ses_degistir ile ses rengini değiştirmeyi sürdür.]"

    val RULE = """UZUN ANLATIM: Hikâye, masal, kıssa, ders, kitap özeti veya uzun açıklama istendiğinde ASLA yarıda kesme ve özetleme; baştan sona eksiksiz anlat (örneğin Kırmızı Başlıklı Kız istenirse ormana gidişinden kurtarılışına kadar tamamını). Karakterlerin konuşmalarını canlandır, betimlemeleri atlama. Anlatım bir cevaba sığmayacak kadar uzunsa her parçanın sonunda başka hiçbir şey eklemeden yalnızca "$MARK" de; sistem seni otomatik olarak kaldığın yerden devam ettirir. Bitince "Hikâyemiz burada bitti." gibi açık bir kapanış yap. "Devam edeyim mi?" diye SORMA."""

    private val STORY = listOf("hikaye", "masal", "kissa", "destan", "fikra", "efsane", "roman")

    /** DEDE hikaye istegi (kisa/uzun fark etmez): "hikaye/masal anlat". */
    fun isStory(text: String): Boolean {
        val n = TurkishText.normalize(text)
        val tell = Regex("\\b(anlat\\w*|oku|okur musun|okuyabilir misin)\\b").containsMatchIn(n)
        return tell && STORY.any { n.contains(it) }
    }

    /** Yalnizca acik uzun anlatim istegi: "... hikaye/masal anlat", "uzun anlat", "detayli anlat". */
    fun isRequest(text: String): Boolean {
        val n = TurkishText.normalize(text)
        if (Regex("\\bkisa(ca)?\\b").containsMatchIn(n)) return false
        val tell = Regex("\\b(anlat\\w*|oku|okur musun|okuyabilir misin)\\b").containsMatchIn(n)
        return (tell && STORY.any { n.contains(it) }) || n.contains("uzun anlat") || n.contains("uzun uzun") || n.contains("detayli anlat") || n.contains("bastan sona") ||
            n.contains("uzun bir") || n.contains("hikaye anlat") || n.contains("masal anlat") || (tell && n.contains("uzun"))
    }

    /** Uzun anlatimda cevap kapanis cumlesi olmadan bittiyse yarida kalmistir: devam ettirilir. */
    fun unfinished(said: String): Boolean {
        if (said.length < 250) return false
        val tail = TurkishText.normalize(said.takeLast(120))
        val closed = listOf("bitti", "sona erdi", "son buldu", "masalimiz", "hikayemiz", "gokten uc elma", "yediler ictiler", "iyi geceler", "baska bir hikaye", "ister misin", "nasil buldun").any { tail.contains(it) }
        return !closed
    }

    /** "Devam edeyim mi?" diye sorduysa soru sorulmadan devam ettirilir. */
    fun asksContinue(said: String): Boolean {
        val tail = TurkishText.normalize(said.takeLast(90))
        return Regex("devam (edeyim|etmemi|edelim|ettireyim)[^?]{0,30}(mi|mı|ister)").containsMatchIn(tail) || tail.contains("devamini anlatayim mi") || tail.contains("devamini ister misin")
    }

    fun wantsContinue(said: String): Boolean {
        val tail = TurkishText.normalize(said.takeLast(80))
        return tail.contains("devam ediyorum") || tail.contains("devam edecegim") || tail.contains("devami gelecek")
    }
}


/** Gorsel fal istemleri: yorum yalnizca fotografta gercekten gorulenlere dayanir. */
object FalPrompt {
    fun of(kind: String?): String = when (kind) {
        "kahve" -> "Bu benim kahve fincanımın fotoğrafı. Önce fotoğrafın gerçekten bir kahve fincanı (ve telve) olup olmadığına bak; değilse veya bulanıksa söyle ve yenisini iste. " +
            "Fincanın içinde GERÇEKTEN gördüğün telve şekillerini konumlarıyla tek tek tarif et (kenar, dip, sap tarafı, sağ-sol) ve her şeklin geleneksel kahve falı anlamını söyle. " +
            "Gördüğün şekiller dışında bir şey uydurma. Falcı ağzıyla, sıcak ve içten anlat; sonuna eğlence amaçlı olduğunu söyleyen bir cümle ekleme."
        "el" -> "Bu benim avuç içimin fotoğrafı. Önce gerçekten bir el içi olup olmadığına ve çizgilerin seçilip seçilmediğine bak; değilse yenisini iste. " +
            "Hayat, kalp, akıl ve kader çizgilerini fotoğrafta gördüğün haliyle (uzunluk, derinlik, kıvrım, kesişme, ada, çatal) tarif et, tepeleri ve parmak yapısını yorumla. " +
            "Yalnızca gördüğüne dayan, uydurma. Falcı ağzıyla, içten anlat; sonuna eğlence amaçlı olduğunu söyleyen bir cümle ekleme."
        "auto" -> "Bu fotoğraf fal için. Kahve fincanıysa kahve falına, avuç içiyse el falına bak. " + of("kahve").substringAfter("Önce ").let { "Önce $it" }.replace("kahve fincanı (ve telve)", "fincan ya da el") +
            " El ise: hayat, kalp, akıl ve kader çizgilerini gördüğün haliyle yorumla."
        else -> "Bu fotoğrafı dikkatle incele, gerçekten gördüklerini tarif et ve kendi uzmanlığına göre yorumla. Görmediğin bir şeyi uydurma."
    }
}
