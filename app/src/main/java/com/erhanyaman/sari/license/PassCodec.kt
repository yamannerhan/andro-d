package com.erhanyaman.sari.license

/**
 * Karakter / sureli erisim kartlari ("ERHN-" anahtarlari). SARI seri anahtarlariyla AYNI Ed25519 anahtar cifti ile imzalanir,
 * ayni licenses.json kayit defterinde (id ile) iptal edilebilir. SARI anahtar bicimi degistirilmez (masaustu uyumu korunur).
 * payload (15 bayt) = [surum=2][birim][miktar(2)][id(6)][karakter(1)][etkinlestirme son tarihi(4, unix sn; 0 = sinirsiz)]
 * birim: 1 saat, 2 gun, 3 hafta, 4 ay(30 gun), 5 yil, 6 sinirsiz.  karakter: 0 = tum premium karakterler.
 */
object PassCodec {
    const val PREFIX = "ERHN"
    val CHIPS = listOf("*", "erhan", "lina", "dede", "doktor", "diyetisyen", "sporcu", "ogretmen", "avukat", "falci", "cocuk", "teknoloji", "uzman")
    val UNITS = mapOf(1 to "saat", 2 to "gün", 3 to "hafta", 4 to "ay", 5 to "yıl", 6 to "sınırsız")
    private val UNIT_MS = mapOf(1 to 3_600_000L, 2 to 86_400_000L, 3 to 7 * 86_400_000L, 4 to 30 * 86_400_000L, 5 to 365 * 86_400_000L)

    data class Pass(val unit: Int, val amount: Int, val id: String, val chipIndex: Int, val activateBy: Long) {
        val chip: String get() = CHIPS.getOrElse(chipIndex) { "?" }
        val unlimited: Boolean get() = unit == 6
        fun durationMs(): Long = if (unlimited) Long.MAX_VALUE else UNIT_MS.getValue(unit) * amount
        fun label(): String = (if (chipIndex == 0) "Tüm karakterler" else chip.uppercase()) + " · " + (if (unlimited) "sınırsız" else "$amount ${UNITS[unit]}")
    }

    fun payload(p: Pass): ByteArray {
        val b = ByteArray(15)
        b[0] = 2; b[1] = p.unit.toByte(); b[2] = (p.amount shr 8).toByte(); b[3] = p.amount.toByte()
        val id = LicenseCodec.hexToBytes(p.id); require(id.size == 6)
        System.arraycopy(id, 0, b, 4, 6)
        b[10] = p.chipIndex.toByte()
        val by = p.activateBy
        for (i in 0 until 4) b[11 + i] = (by shr (24 - 8 * i)).toByte()
        return b
    }

    fun decode(key: String?, publicKeyHex: String = LicenseCodec.PUBLIC_KEY_HEX): Pass? {
        var raw = (key ?: "").uppercase().filter { it in 'A'..'Z' || it in '2'..'7' }
        if (!raw.startsWith(PREFIX)) return null
        raw = raw.substring(PREFIX.length)
        val b = LicenseCodec.base32Decode(raw) ?: return null
        if (b.size != 15 + 64 || b[0].toInt() != 2) return null
        val payload = b.copyOfRange(0, 15)
        if (!LicenseCodec.verify(LicenseCodec.hexToBytes(publicKeyHex), payload, b.copyOfRange(15, 79))) return null
        val unit = payload[1].toInt() and 0xFF
        val amount = ((payload[2].toInt() and 0xFF) shl 8) or (payload[3].toInt() and 0xFF)
        val chip = payload[10].toInt() and 0xFF
        if (unit !in UNITS || chip !in CHIPS.indices || (unit != 6 && amount <= 0)) return null
        var by = 0L
        for (i in 11 until 15) by = (by shl 8) or (payload[i].toLong() and 0xFF)
        return Pass(unit, amount, payload.copyOfRange(4, 10).joinToString("") { "%02x".format(it.toInt() and 0xFF) }, chip, by)
    }

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    fun base32Encode(data: ByteArray): String {
        val sb = StringBuilder(); var buffer = 0; var bits = 0
        for (x in data) {
            buffer = (buffer shl 8) or (x.toInt() and 0xFF); bits += 8
            while (bits >= 5) { bits -= 5; sb.append(ALPHABET[(buffer shr bits) and 31]) }
        }
        if (bits > 0) sb.append(ALPHABET[(buffer shl (5 - bits)) and 31])
        return sb.toString()
    }

    fun format(prefix: String, raw: String) = prefix + "-" + raw.chunked(5).joinToString("-")
}
