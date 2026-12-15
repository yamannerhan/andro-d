package com.erhanyaman.sari

import com.erhanyaman.sari.license.LicenseCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Test vektorleri ORIJINAL masaustu kodu (kaynak/sistem/desktop_control/ed25519.py + license_tools.make_key mantigi)
 * ile bir TEST anahtar cifti kullanilarak uretildi. Boylece Android decode'unun masaustu ile birebir uyumlu oldugu dogrulanir.
 */
class LicenseCodecTest {
    private val testPub = "3f2d5bc90a4dd4ba608992db53c0d2607eeea0e0a4d41491487ba1b1026d9106"
    private val k4 = "SARI-AECC5-ZVJFU-6PSAA-AAAAO-VM2PJ-BAV6I-HDEZ5-423QO-MCUKC-UJV72-C2TQK-S55OS-EY6CY-7D34P-BG67X-EGQBH-QLW7K-4F7IN-277FM-MB763-LMCB2-ELBIX-SCLQK-YG3EK-BE"
    private val k1 = "SARI-AEA2D-MWD2T-S7M4G-33CAG-G76BF-WYOTE-WFZDZ-SJC32-7G7S2-27CXA-ZBAZG-XVRUH-AWKTM-2XJCH-VVDXW-K2LXC-2LXS2-KCBLD-TORT3-6M457-L7ESP-7QN3F-OG7GT-VATK4-BY"

    @Test fun decodesUnlimitedKey() {
        val d = LicenseCodec.decode(k4, testPub)
        assertNotNull(d)
        assertEquals(4, d!!.planCode)
        assertEquals("sinirsiz", d.plan.name)
        assertEquals("2ee6a92d3cf9", d.id)
        assertEquals(0L, d.activateBy)
    }

    @Test fun decodesDailyKeyWithActivationDeadline() {
        val d = LicenseCodec.decode(k1, testPub)!!
        assertEquals("gunluk", d.plan.name)
        assertEquals(1, d.plan.days)
        assertEquals("a1b2c3d4e5f6", d.id)
        assertEquals(1893456000L, d.activateBy)
    }

    @Test fun toleratesLowercaseSpacesAndMissingPrefix() {
        assertNotNull(LicenseCodec.decode("  " + k4.lowercase().replace("-", " ") + " ", testPub))
        assertNotNull(LicenseCodec.decode(k4.removePrefix("SARI-"), testPub))
    }

    @Test fun rejectsTamperedKey() {
        val chars = k4.toCharArray()
        val idx = 12
        chars[idx] = if (chars[idx] == 'A') 'B' else 'A'
        assertNull(LicenseCodec.decode(String(chars), testPub))
    }

    @Test fun rejectsKeySignedByOtherKeyAgainstProductionKey() {
        // Test anahtariyla imzalanmis seri, gercek SARI acik anahtariyla dogrulanmamali
        assertNull(LicenseCodec.decode(k4))
    }

    @Test fun rejectsGarbage() {
        assertNull(LicenseCodec.decode(""))
        assertNull(LicenseCodec.decode("SARI-12345"))
        assertNull(LicenseCodec.decode(null))
    }

    @Test fun productionPublicKeyUnchanged() {
        assertEquals("c099eedace20dbbec201cce9b388b90fdc764f9c2719f920fb3de0a91a8fe4cb", LicenseCodec.PUBLIC_KEY_HEX)
    }
}
