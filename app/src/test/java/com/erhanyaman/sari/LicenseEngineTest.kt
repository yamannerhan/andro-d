package com.erhanyaman.sari

import com.erhanyaman.sari.license.LicenseEngine
import com.erhanyaman.sari.license.LicenseEngine.RegistryResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenseEngineTest {
    private val testPub = "3f2d5bc90a4dd4ba608992db53c0d2607eeea0e0a4d41491487ba1b1026d9106"
    private val k4 = "SARI-AECC5-ZVJFU-6PSAA-AAAAO-VM2PJ-BAV6I-HDEZ5-423QO-MCUKC-UJV72-C2TQK-S55OS-EY6CY-7D34P-BG67X-EGQBH-QLW7K-4F7IN-277FM-MB763-LMCB2-ELBIX-SCLQK-YG3EK-BE"
    private val k1 = "SARI-AEA2D-MWD2T-S7M4G-33CAG-G76BF-WYOTE-WFZDZ-SJC32-7G7S2-27CXA-ZBAZG-XVRUH-AWKTM-2XJCH-VVDXW-K2LXC-2LXS2-KCBLD-TORT3-6M457-L7ESP-7QN3F-OG7GT-VATK4-BY"

    class MemStore : LicenseEngine.KeyValueStore {
        val m = HashMap<String, String>()
        override fun get(name: String) = m[name]
        override fun put(name: String, value: String) { m[name] = value }
        override fun delete(name: String) { m.remove(name) }
    }

    private var now = 1_800_000_000L
    private var reg: RegistryResult = RegistryResult.Ok(mapOf("2ee6a92d3cf9" to "active", "a1b2c3d4e5f6" to "active"))
    private val store = MemStore()
    private val engine = LicenseEngine(store, { reg }, { now }, testPub)

    @Test fun noKey() = assertFalse(engine.status("r").valid)

    @Test fun activeUnlimited() {
        val s = engine.activate(k4, "yamannerhan/erhann")
        assertTrue(s.text, s.valid)
        assertEquals("Sınırsız", s.tier)
        assertEquals(0L, s.expires)
    }

    @Test fun revokedInRegistryIsRejectedAndNotStored() {
        reg = RegistryResult.Ok(mapOf("2ee6a92d3cf9" to "revoked"))
        val s = engine.activate(k4, "r")
        assertFalse(s.valid)
        assertEquals(null, store.get(LicenseEngine.KEY))
    }

    @Test fun missingFromRegistryIsRejected() {
        reg = RegistryResult.Ok(emptyMap())
        assertFalse(engine.activate(k4, "r").valid)
    }

    @Test fun registryAbsentMeansSignatureIsEnough() {
        reg = RegistryResult.Missing
        assertTrue(engine.activate(k4, "r").valid)
    }

    @Test fun dailyExpiresAfterOneDay() {
        assertTrue(engine.activate(k1, "r").valid)
        now += 23 * 3600
        assertTrue(engine.status("r").valid)
        now += 2 * 3600
        val s = engine.status("r")
        assertFalse(s.valid)
        assertTrue(s.text.contains("süresi doldu"))
    }

    @Test fun activationDeadlinePassed() {
        now = 1893456000L + 10
        assertFalse(engine.activate(k1, "r").valid)
    }

    @Test fun offlineGraceSevenDays() {
        assertTrue(engine.activate(k4, "r").valid)
        reg = RegistryResult.Offline
        now += 6 * 86400
        assertTrue(engine.status("r").valid)
        now += 2 * 86400
        assertFalse(engine.status("r").valid)
    }

    @Test fun laterRevocationDetectedOnRecheck() {
        assertTrue(engine.activate(k4, "r").valid)
        reg = RegistryResult.Ok(mapOf("2ee6a92d3cf9" to "revoked"))
        now += 7 * 3600 // 6 saatlik yeniden kontrol suresi gecti
        assertFalse(engine.status("r").valid)
    }

    @Test fun clockRollbackDoesNotExtendDaily() {
        assertTrue(engine.activate(k1, "r").valid)
        now += 25 * 3600
        assertFalse(engine.status("r").valid)
        now -= 10 * 86400 // saati geri al
        assertFalse(engine.status("r").valid)
    }
}
