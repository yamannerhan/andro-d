package com.erhanyaman.sari.license

/**
 * Karakter / sureli erisim kartlari ("ERHN-" anahtarlari). SARI seri anahtarlariyla AYNI Ed25519 anahtar cifti ile imzalanir,
 * ayni licenses.json kayit defterinde (id ile) iptal edilebilir. SARI anahtar bicimi degistirilmez (masaustu uyumu korunur).
 * v2 (15 bayt) = [2][birim][miktar(2)][id(6)][karakter(1)][etkinlestirme son tarihi(4)]
 * v3 (16 bayt) = [3][birim][miktar(2)][id(6)][karakter maskesi(2)][etkinlestirme son tarihi(4)]  (bit i -> CHIPS[i+1]; 0 = tumu)
 * birim: 1 saat, 2 gun, 3 hafta, 4 ay(30 gun), 5 yil, 6 sinirsiz.  karakter: 0 = tum premium karakterler.
 */
object PassCodec {
    const val PREFIX = "ERHN"
    val CHIPS = listOf("*", "erhan", "lina", "dede", "doktor", "diyetisyen", "sporcu", "ogretmen", "avukat", "falci", "cocuk", "teknoloji", "uzman", "furkan", "deli", "fm", "dayi")
    val UNITS = mapOf(1 to "saat", 2 to "gün", 3 to "hafta", 4 to "ay", 5 to "yıl", 6 to "sınırsız")
    private val UNIT_MS = mapOf(1 to 3_600_000L, 2 to 86_400_000L, 3 to 7 * 86_400_000L, 4 to 30 * 86_400_000L, 5 to 365 * 86_400_000L)

    data class Pass(val unit: Int, val amount: Int, val id: String, val chipIndex: Int, val activateBy: Long, val mask: Int = -1) {
        /** Acilan karakterler; bos liste = tum karakterler. */
        val chips: List<String> get() = when {
            mask > 0 -> CHIPS.drop(1).filterIndexed { i, _ -> (mask shr i) and 1 == 1 }
            mask == 0 || chipIndex == 0 -> emptyList()
            else -> listOf(CHIPS.getOrElse(chipIndex) { "?" })
        }
        val all: Boolean get() = chips.isEmpty()
        val chip: String get() = chips.firstOrNull() ?: "*"
        fun opens(chipId: String) = all || chipId in chips
        val unlimited: Boolean get() = unit == 6
        fun durationMs(): Long = if (unlimited) Long.MAX_VALUE else UNIT_MS.getValue(unit) * amount
        fun label(): String = (if (all) "Tüm karakterler" else chips.joinToString(", ") { it.uppercase() }) + " · " + (if (unlimited) "sınırsız" else "$amount ${UNITS[unit]}")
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

    fun decode(key: String?): Pass? = LicenseCodec.TRUSTED.firstNotNullOfOrNull { decode(key, it) }

    fun decode(key: String?, publicKeyHex: String): Pass? {
        var raw = (key ?: "").uppercase().filter { it in 'A'..'Z' || it in '2'..'7' }
        if (!raw.startsWith(PREFIX)) return null
        raw = raw.substring(PREFIX.length)
        val b = LicenseCodec.base32Decode(raw) ?: return null
        if (b.size == 16 + 64 && b[0].toInt() == 3) return decodeV3(b, publicKeyHex)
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

    private fun decodeV3(b: ByteArray, publicKeyHex: String): Pass? {
        val payload = b.copyOfRange(0, 16)
        if (!LicenseCodec.verify(LicenseCodec.hexToBytes(publicKeyHex), payload, b.copyOfRange(16, 80))) return null
        val unit = payload[1].toInt() and 0xFF
        val amount = ((payload[2].toInt() and 0xFF) shl 8) or (payload[3].toInt() and 0xFF)
        val mask = ((payload[10].toInt() and 0xFF) shl 8) or (payload[11].toInt() and 0xFF)
        if (unit !in UNITS || (unit != 6 && amount <= 0) || mask >= (1 shl (CHIPS.size - 1))) return null
        var by = 0L
        for (i in 12 until 16) by = (by shl 8) or (payload[i].toLong() and 0xFF)
        return Pass(unit, amount, payload.copyOfRange(4, 10).joinToString("") { "%02x".format(it.toInt() and 0xFF) }, 0, by, mask)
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
