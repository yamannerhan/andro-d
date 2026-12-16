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
}
