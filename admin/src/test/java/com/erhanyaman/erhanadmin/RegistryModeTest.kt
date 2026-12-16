package com.erhanyaman.erhanadmin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RegistryModeTest {
    @Test fun modeDefaultsToOffWhenAbsent() {
        val m = Registry.mode("""{"keys":[]}""")
        assertFalse(m.serbest)
        assertEquals("", m.whatsapp)
    }

    @Test fun setModeRoundTrips() {
        val t = Registry.setMode("""{"keys":[]}""", true, "905369585490")
        val m = Registry.mode(t)
        assertTrue(m.serbest)
        assertEquals("905369585490", m.whatsapp)
    }

    @Test fun setModeDoesNotTouchExistingKeysOrUnknownFields() {
        // Masaustu Go panelinin gercek licenses.json'unda bilmedigimiz alanlar da olabilir
        // (device/owner/type/chip/unit/amount); mode yazarken bunlar KAYBOLMAMALI.
        val before = """{"keys":[{"id":"abc","plan":"sinirsiz","status":"active","device":"ERH-X","owner":"Ali","chip":"*"}],"extra_field":"kalmali"}"""
        val after = Registry.setMode(before, true, "905369585490")
        val keys = Registry.keys(after)
        assertEquals(1, keys.size)
        assertEquals("ERH-X", keys[0].device)
        assertEquals("Ali", keys[0].owner)
        assertTrue(after.contains("extra_field"))
        assertTrue(Registry.mode(after).serbest)
    }

    @Test fun setModeIsIdempotentAcrossToggles() {
        var t = Registry.setMode("""{"keys":[]}""", true, "905369585490")
        t = Registry.setMode(t, false, "905369585490")
        val m = Registry.mode(t)
        assertFalse(m.serbest)
        assertEquals("905369585490", m.whatsapp)
    }

    @Test fun perPlatformModesKeepKeysAndLegacyField() {
        val before = """{"keys":[{"id":"abc","status":"active","device":"ERH-X"}],"mode":{"serbest":true,"whatsapp":"905369585490"}}"""
        val until = System.currentTimeMillis() + 2 * 86_400_000L
        val after = Registry.setModes(before, Registry.Side(true, until), Registry.Side(false), "905369585490")
        val m = Registry.mode(after)
        assertTrue(m.pc.active()); assertEquals(until, m.pc.until)
        assertFalse(m.android.active())
        assertTrue(m.serbest) // eski PC surumleri icin
        assertEquals("ERH-X", Registry.keys(after)[0].device)
        assertFalse(Registry.Side(true, System.currentTimeMillis() - 1).active())
        // eski yapi: pc alani yoksa eski serbest alani PC icin gecerli, Android lisansli
        val old = Registry.mode(before)
        assertTrue(old.pc.active()); assertFalse(old.android.active())
    }
}
