package com.erhanyaman.erhanadmin

import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import java.security.SecureRandom

/**
 * Kullanici uygulamasiyla ve masaustu SARI (license_tools.py) ile BIREBIR uyumlu anahtar uretimi.
 *  SARI-: payload = [1][plan][id6][etkinlestirme son tarihi 4]  plan: 1 gunluk, 2 haftalik, 3 yillik, 4 sinirsiz
 *  ERHN-: payload = [2][birim][miktar2][id6][karakter1][etkinlestirme son tarihi 4]
 *         birim: 1 saat, 2 gun, 3 hafta, 4 ay, 5 yil, 6 sinirsiz; karakter 0 = tum premium karakterler
 */
object Crypto {
    val PLANS = linkedMapOf("gunluk" to 1, "haftalik" to 2, "yillik" to 3, "sinirsiz" to 4)
    val CHIPS = listOf("*", "erhan", "lina", "dede", "doktor", "diyetisyen", "sporcu", "ogretmen", "avukat", "falci", "cocuk", "teknoloji", "uzman", "furkan", "deli", "fm", "dayi")
    val CHIP_NAMES = listOf("Tüm karakterler", "ERHAN", "LİNA", "DEDE", "DOKTOR", "DİYETİSYEN", "SPORCU", "ÖĞRETMEN", "AVUKAT", "FALCI", "YARAMAZ ÇOCUK", "TEKNOLOJİ", "UZMAN", "FURKAN", "DELİ", "ERO FM", "DAYI")
    val UNITS = linkedMapOf(1 to "Saatlik", 2 to "Günlük", 3 to "Haftalık", 4 to "Aylık", 5 to "Yıllık", 6 to "Sınırsız")
    private val rnd = SecureRandom()

    fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    fun unhex(s: String): ByteArray = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    /** Dosyadan/metinden ozel anahtar: 64 hex karakter veya 32 baytlik ikili dosya. */
    fun parseSeed(bytes: ByteArray): String? {
        // Gizli dosyalar zip'i secildiyse icindeki ozel anahtar dosyasini bul (mobil_ozel_anahtar.txt / ..._yonetici_anahtari.txt)
        if (bytes.size > 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte()) {
            return runCatching {
                java.util.zip.ZipInputStream(bytes.inputStream()).use { z ->
                    var found: String? = null
                    while (found == null) {
                        val e = z.nextEntry ?: break
                        val n = e.name.lowercase()
                        if (!e.isDirectory && (n.contains("ozel_anahtar") || n.contains("yonetici_anahtari")) && !n.contains("acik"))
                            found = parseSeed(z.readBytes().take(4096).toByteArray())
                    }
                    found
                }
            }.getOrNull()
        }
        val txt = String(bytes, Charsets.UTF_8).lowercase().filter { it in '0'..'9' || it in 'a'..'f' }
        if (txt.length == 64) return txt
        if (bytes.size == 32) return hex(bytes)
        if (bytes.size == 64) return hex(bytes.copyOfRange(0, 32)) // tohum+acik anahtar bicimi
        return null
    }

    fun publicKey(seedHex: String): String = hex(Ed25519PrivateKeyParameters(unhex(seedHex.trim().lowercase()), 0).generatePublicKey().encoded)

    fun sign(seed: ByteArray, msg: ByteArray): ByteArray {
        val s = Ed25519Signer(); s.init(true, Ed25519PrivateKeyParameters(seed, 0)); s.update(msg, 0, msg.size); return s.generateSignature()
    }

    fun verify(pubHex: String, msg: ByteArray, sig: ByteArray): Boolean = runCatching {
        val s = Ed25519Signer(); s.init(false, Ed25519PublicKeyParameters(unhex(pubHex), 0)); s.update(msg, 0, msg.size); s.verifySignature(sig)
    }.getOrDefault(false)

    private const val A = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
    fun b32(data: ByteArray): String {
        val sb = StringBuilder(); var buf = 0; var bits = 0
        for (x in data) { buf = (buf shl 8) or (x.toInt() and 0xFF); bits += 8; while (bits >= 5) { bits -= 5; sb.append(A[(buf shr bits) and 31]) } }
        if (bits > 0) sb.append(A[(buf shl (5 - bits)) and 31])
        return sb.toString()
    }
    private fun fmt(prefix: String, raw: String) = prefix + "-" + raw.chunked(5).joinToString("-")
    private fun be4(v: Long) = ByteArray(4) { (v shr (24 - 8 * it)).toByte() }

    data class Made(val key: String, val id: String)

    /** Masaustu make_key ile ayni: activateDays = 0 ise etkinlestirme son tarihi yok. */
    fun makeSari(seed: ByteArray, plan: String, activateDays: Int = 365, id: ByteArray = ByteArray(6).also { rnd.nextBytes(it) }, nowSec: Long = System.currentTimeMillis() / 1000): Made {
        val by = if (activateDays > 0) nowSec + activateDays * 86400L else 0L
        val payload = byteArrayOf(1, PLANS.getValue(plan).toByte()) + id + be4(by)
        return Made(fmt("SARI", b32(payload + sign(seed, payload))), hex(id))
    }

    /** Coklu karakter karti (v3). chips bos = tum karakterler. */
    fun maskOf(chips: Collection<String>): Int = chips.fold(0) { m, id -> val i = CHIPS.indexOf(id); if (i >= 1) m or (1 shl (i - 1)) else m }

    fun makeMulti(seed: ByteArray, unit: Int, amount: Int, chips: Collection<String>, activateDays: Int = 365, id: ByteArray = ByteArray(6).also { rnd.nextBytes(it) }, nowSec: Long = System.currentTimeMillis() / 1000): Made {
        require(unit in UNITS && (unit == 6 || amount in 1..65535))
        val mask = maskOf(chips)
        val by = if (activateDays > 0) nowSec + activateDays * 86400L else 0L
        val payload = byteArrayOf(3, unit.toByte(), (amount shr 8).toByte(), amount.toByte()) + id + byteArrayOf((mask shr 8).toByte(), mask.toByte()) + be4(by)
        return Made(fmt("ERHN", b32(payload + sign(seed, payload))), hex(id))
    }

    fun makePass(seed: ByteArray, unit: Int, amount: Int, chipIndex: Int, activateDays: Int = 365, id: ByteArray = ByteArray(6).also { rnd.nextBytes(it) }, nowSec: Long = System.currentTimeMillis() / 1000): Made {
        require(unit in UNITS && chipIndex in CHIPS.indices && (unit == 6 || amount in 1..65535))
        val by = if (activateDays > 0) nowSec + activateDays * 86400L else 0L
        val payload = byteArrayOf(2, unit.toByte(), (amount shr 8).toByte(), amount.toByte()) + id + byteArrayOf(chipIndex.toByte()) + be4(by)
        return Made(fmt("ERHN", b32(payload + sign(seed, payload))), hex(id))
    }

    /** Okunabilir rastgele promosyon kodu (karisan harfler yok). */
    fun randomCode(prefix: String = "ERHAN"): String {
        val al = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return prefix + "-" + (1..6).map { al[rnd.nextInt(al.length)] }.joinToString("")
    }

    // ---- promosyon: kullanici uygulamasindaki PromoCodes ile ayni ----
    fun promoHash(code: String, salt: String): String = hex(java.security.MessageDigest.getInstance("SHA-256").digest((salt + code.trim().uppercase()).toByteArray()))

    private fun aesKey(code: String, salt: String): javax.crypto.spec.SecretKeySpec {
        val f = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return javax.crypto.spec.SecretKeySpec(f.generateSecret(javax.crypto.spec.PBEKeySpec(code.trim().uppercase().toCharArray(), salt.toByteArray(), 20000, 256)).encoded, "AES")
    }

    fun promoEncrypt(code: String, salt: String, plain: String): String {
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        c.init(javax.crypto.Cipher.ENCRYPT_MODE, aesKey(code, salt), javax.crypto.spec.GCMParameterSpec(128, iv))
        return java.util.Base64.getEncoder().encodeToString(iv + c.doFinal(plain.toByteArray(Charsets.UTF_8)))
    }

    fun promoDecrypt(code: String, salt: String, data: String): String? = runCatching {
        val all = java.util.Base64.getDecoder().decode(data)
        val c = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding")
        c.init(javax.crypto.Cipher.DECRYPT_MODE, aesKey(code, salt), javax.crypto.spec.GCMParameterSpec(128, all, 0, 12))
        String(c.doFinal(all, 12, all.size - 12), Charsets.UTF_8)
    }.getOrNull()

    fun newSalt(): String = hex(ByteArray(8).also { rnd.nextBytes(it) })
}
