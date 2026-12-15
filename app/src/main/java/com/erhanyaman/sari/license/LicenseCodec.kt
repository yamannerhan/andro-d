package com.erhanyaman.sari.license

import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer

/**
 * Masaustu SARI'daki desktop_control/license_tools.py ile BIREBIR ayni seri anahtar bicimi.
 * Anahtar: "SARI-" + base32(payload[12] + Ed25519 imza[64]).
 * payload = [surum=1][plan][id(6 bayt)][etkinlestirme son tarihi (4 bayt, big-endian, unix sn)]
 * Uygulamada yalnizca DOGRULAMA (acik) anahtari vardir; anahtar uretimi sari_yonetici.py'de kalir.
 */
object LicenseCodec {
    /** license_tools.py PUBLIC_KEY ile ayni. DEGISTIRME. */
    const val PUBLIC_KEY_HEX = "c099eedace20dbbec201cce9b388b90fdc764f9c2719f920fb3de0a91a8fe4cb"
    /** ERHAN AI Yonetici (telefon) imza anahtari. Masaustu anahtari yanina eklenir, onu degistirmez. */
    const val MOBILE_PUBLIC_KEY_HEX = "ffd06f1673ddacf3d4e3df89ef2d479d5cc7d3cecac359b40de3567de271bb88"
    val TRUSTED = listOf(PUBLIC_KEY_HEX, MOBILE_PUBLIC_KEY_HEX)
    private const val PREFIX = "SARI"

    data class Plan(val name: String, val days: Int)

    val PLANS = mapOf(
        1 to Plan("gunluk", 1),
        2 to Plan("haftalik", 7),
        3 to Plan("yillik", 365),
        4 to Plan("sinirsiz", 0),
    )
    val TIER = mapOf("gunluk" to "Misafir", "haftalik" to "Pro", "yillik" to "Pro", "sinirsiz" to "Sınırsız")

    data class Decoded(val planCode: Int, val id: String, val activateBy: Long) {
        val plan: Plan get() = PLANS.getValue(planCode)
    }

    /** Guvenilen tum anahtarlarla dener (masaustu + yonetici uygulamasi). */
    fun decode(key: String?): Decoded? = TRUSTED.firstNotNullOfOrNull { decode(key, it) }

    fun decode(key: String?, publicKeyHex: String): Decoded? {
        var raw = (key ?: "").uppercase().filter { it in 'A'..'Z' || it in '2'..'7' }
        if (raw.startsWith(PREFIX)) raw = raw.substring(PREFIX.length)
        val b = base32Decode(raw) ?: return null
        if (b.size != 12 + 64 || b[0].toInt() != 1) return null
        val payload = b.copyOfRange(0, 12)
        val sig = b.copyOfRange(12, 76)
        if (!verify(hexToBytes(publicKeyHex), payload, sig)) return null
        val plan = payload[1].toInt() and 0xFF
        if (plan !in PLANS) return null
        val id = payload.copyOfRange(2, 8).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
        var by = 0L
        for (i in 8 until 12) by = (by shl 8) or (payload[i].toLong() and 0xFF)
        return Decoded(plan, id, by)
    }

    fun verify(publicKey: ByteArray, msg: ByteArray, sig: ByteArray): Boolean = try {
        val s = Ed25519Signer()
        s.init(false, Ed25519PublicKeyParameters(publicKey, 0))
        s.update(msg, 0, msg.size)
        s.verifySignature(sig)
    } catch (e: Exception) {
        false
    }

    private const val ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    /** RFC 4648 base32 (Python base64.b32decode ile ayni sonuc; dolgu gerekmez). */
    fun base32Decode(s: String): ByteArray? {
        if (s.isEmpty()) return null
        // Python b32decode yalnizca gecerli uzunluklari kabul eder (8'lik blokta 2,4,5,7,8 karakter)
        if ((s.length % 8) !in setOf(0, 2, 4, 5, 7)) return null
        val out = java.io.ByteArrayOutputStream()
        var buffer = 0L
        var bits = 0
        for (c in s) {
            val v = ALPHABET.indexOf(c)
            if (v < 0) return null
            buffer = (buffer shl 5) or v.toLong()
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.write(((buffer shr bits) and 0xFF).toInt())
            }
        }
        return out.toByteArray()
    }

    fun hexToBytes(hex: String): ByteArray = ByteArray(hex.length / 2) { i ->
        hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
    }
}
