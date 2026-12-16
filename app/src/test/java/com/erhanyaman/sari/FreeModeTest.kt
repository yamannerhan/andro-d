package com.erhanyaman.sari

import com.erhanyaman.sari.license.FreeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FreeModeTest {
    @Test fun androidSideOnly() {
        val now = 1_800_000_000_000L
        val j = """{"keys":[],"mode":{"serbest":true,"pc":{"serbest":true,"until":0},"android":{"serbest":true,"until":${now + 2 * 86_400_000L}}}}"""
        val s = FreeMode.parse(j)!!
        assertTrue(s.active(now)); assertFalse(s.active(now + 3 * 86_400_000L))
        // PC serbest olsa da android alani yoksa Android'de lisans istenir
        assertFalse(FreeMode.parse("""{"mode":{"serbest":true}}""")!!.active(now))
        assertTrue(FreeMode.parse("""{"mode":{"android":{"serbest":true,"until":0}}}""")!!.active(now))
        assertEquals(FreeMode.State(), FreeMode.parse("""{"keys":[]}"""))
    }
}
