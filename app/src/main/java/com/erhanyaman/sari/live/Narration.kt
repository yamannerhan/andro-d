package com.erhanyaman.sari.live

import com.erhanyaman.sari.command.TurkishText

/** Uzun anlatim kurallari: hikaye/masal/ders yarida kesilmeden, gerekirse parca parca otomatik devam eder. */
object Narration {
    const val MARK = "devam ediyorum"
    const val CONTINUE = "[Sistem: Kaldığın yerden, önceki kısmı tekrar etmeden anlatmaya devam et.]"

    val RULE = """UZUN ANLATIM: Hikâye, masal, kıssa, ders, kitap özeti veya uzun açıklama istendiğinde ASLA yarıda kesme ve özetleme; baştan sona eksiksiz anlat (örneğin Kırmızı Başlıklı Kız istenirse ormana gidişinden kurtarılışına kadar tamamını). Karakterlerin konuşmalarını canlandır, betimlemeleri atlama. Anlatım bir cevaba sığmayacak kadar uzunsa her parçanın sonunda başka hiçbir şey eklemeden yalnızca "$MARK" de; sistem seni otomatik olarak kaldığın yerden devam ettirir. Bitince "Hikâyemiz burada bitti." gibi açık bir kapanış yap. "Devam edeyim mi?" diye SORMA."""

    private val ASK = listOf("anlat", "hikaye", "masal", "kissa", "destan", "oku", "ozetle", "detayli", "uzun uzun", "ders anlat", "konu anlat")

    fun isRequest(text: String): Boolean {
        val n = TurkishText.normalize(text)
        if (n.contains("kisa") || n.contains("ozetle kisaca")) return false
        return ASK.any { n.contains(it) }
    }

    fun wantsContinue(said: String): Boolean {
        val tail = TurkishText.normalize(said.takeLast(80))
        return tail.contains("devam ediyorum") || tail.contains("devam edecegim") || tail.contains("devami gelecek")
    }
}
