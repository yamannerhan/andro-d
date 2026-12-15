package com.erhanyaman.erhanadmin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Masaustu SARI'nin ed25519.py uygulamasiyla uretilen vektorlerle birebir karsilastirma (RFC 8032 test tohumu). */
class AdminCryptoTest {
    private val seed = Crypto.unhex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")

    @Test fun publicKeyMatchesDesktop() {
        assertEquals("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a", Crypto.publicKey("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60"))
    }

    @Test fun serialIdenticalToDesktop() {
        val m = Crypto.makeSari(seed, "sinirsiz", 0, Crypto.unhex("a1b2c3d4e5f6"))
        assertEquals("SARI-AECKD-MWD2T-S7MAA-AAAAG-O56UM-IKS7Q-2HRME-DOFNY-QZNBL-HZCVS-X2KFM-SUJTX-FO6GG-QH6PQ-RE2E6-IB3VT-5EGA2-WTIOR-E4CRE-S2JLU-ZVMNJ-JWMB7-PDUEM-EYL5B-A4", m.key)
        assertEquals("a1b2c3d4e5f6", m.id)
    }

    @Test fun passIdenticalToReference() {
        val m = Crypto.makePass(seed, 1, 3, 9, 0, Crypto.unhex("0102030405ff"))
        assertEquals("ERHN-AIAQA-AYBAI-BQIBP-7BEAA-AAAAD-ST5YS-G6H4H-GX2PY-ONDET-L4GUV-MW265-RCO4Q-PNUMR-G6NOG-LZ6WP-PACS6-5LGDB-JLC3K-BQXIZ-LCWHQ-NQAR2-53K72-CI4OD-SNZCX-XMQ4U-CQ", m.key)
    }

    @Test fun multiCharacterIdenticalToReference() {
        val m = Crypto.makeMulti(seed, 2, 2, listOf("dede", "falci"), 0, Crypto.unhex("0a0b0c0d0e0f"))
        assertEquals("ERHN-AMBAA-AQKBM-GA2DQ-PAECA-AAAAA-BGZPY-RR5PJ-DBHE4-BMR75-HEFX6-ALFZG-AGK6N-LRTMX-G44O2-CKDJI-C2FEC-XMZWQ-NSFPL-UYIJM-CTSJR-6LE3M-BIJKA-LX3TY-GDGBZ-7W3RI-FQG", m.key)
        assertEquals(0, Crypto.maskOf(emptyList()))
        assertEquals("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60", Crypto.parseSeed("9D61B19DEFFD5A60BA844AF492EC2CC44449C5697B326919703BAC031CAE7F60\n".toByteArray()))
        assertEquals("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60", Crypto.parseSeed(seed))
    }

    @Test fun promoRoundTripHidesCode() {
        val json = Registry.addPromo("", "ERHAN-ABC123", "ERHN-XYZ", "2027-01-01", "not", "DEDE · 1 gün", salt = "0011223344556677")
        assertFalse(json.contains("ERHAN-ABC123"))
        assertFalse(json.contains("ERHN-XYZ"))
        val o = org.json.JSONObject(json).getJSONArray("promos").getJSONObject(0)
        assertEquals(Crypto.promoHash("erhan-abc123", "0011223344556677"), o.getString("h"))
        assertEquals("ERHN-XYZ", Crypto.promoDecrypt("erhan-abc123", o.getString("salt"), o.getString("data")))
    }

    @Test fun registryKeepsDesktopFormat() {
        val t = Registry.addKey("""{"keys":[{"id":"2ee6a92d3cf9","plan":"sinirsiz","note":"a","status":"active","created":"2026-12-14"}]}""", "aabbccddeeff", "1gun", "x", mapOf("type" to "kart", "chip" to "dede"))
        val rows = Registry.keys(t)
        assertEquals(2, rows.size)
        assertEquals("2ee6a92d3cf9", rows[0].id)
        assertEquals("dede", rows[1].chip)
        assertTrue(Registry.keys(Registry.setStatus(t, "aabbccddeeff", "revoked"))[1].status == "revoked")
        val m = Registry.addMessage("", "m1", "Merhaba", "Yeni sürüm", "", 0, 5)
        assertEquals(1, Registry.messages(m).size)
        assertEquals(0, Registry.messages(Registry.removeMessage(m, "m1")).size)
    }
}

class SelfUpdateTest {
    @Test fun parseManifest() {
        val sha = "a".repeat(64)
        val r = SelfUpdate.parse("""{"versionCode":21,"version":"1.0.21","apk":"ERHAN-AI-Yonetici-1.0.21.apk","size":10,"sha256":"$sha"}""", "https://x/")!!
        assertEquals("https://x/ERHAN-AI-Yonetici-1.0.21.apk", r.url)
        assertEquals(null, SelfUpdate.parse("""{"versionCode":21,"apk":"../a.apk","sha256":"$sha"}""", "https://x/"))
    }
}

class PushSignTest {
    @Test fun signedMessageVerifiesWithPublicKey() {
        val seed = Crypto.unhex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
        val s = Push.sign(seed, "m1", 1234L, "Başlık", "Gövde ğüş", "", "ERH-AAAAAA")
        val o = org.json.JSONObject(s)
        assertTrue(Crypto.verify("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a", Push.canonical(o).toByteArray(), Crypto.unhex(o.getString("sig"))))
        println("PUSHVEC " + s)
    }
}
