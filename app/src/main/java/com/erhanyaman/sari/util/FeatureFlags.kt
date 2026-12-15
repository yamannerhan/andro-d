package com.erhanyaman.sari.util

/**
 * Henuz yayina hazir olmayan moduller. Kodlari duruyor (modüler), ancak menude ve uygulamada gosterilmez.
 * Ileride acmak icin ilgili bayragi true yapmak yeterli.
 */
object FeatureFlags {
    /** Gorsel uretme (Goruntu Olustur araci, karakter gorseli uretimi). */
    const val IMAGE_GENERATION = false
    /** Metin / rapor / tutanak olusturma araci. */
    const val TEXT_CREATION = false
    /** PDF, Word, Excel dosya analizi ve dosya uretimi. */
    const val FILE_TOOLS = false
    /** Araclar menusu (ceviri, urun karsilastirma vb.) - simdilik "cok yakinda". */
    const val TOOLS_MENU = false

    fun toolVisible(id: String) = when (id) {
        "image" -> IMAGE_GENERATION
        "text" -> TEXT_CREATION
        "file" -> FILE_TOOLS
        else -> true
    }
}
