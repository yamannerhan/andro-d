package com.erhanyaman.erhanadmin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SeasonStoreTest {
    @Test fun seasonRoundTrip() {
        val c = Store.DEFAULT.copy(season = "yilbasi", hats = false, seasonText = "Mutlu yıllar!")
        val back = Store.parse(Store.toJson(c))
        assertEquals("yilbasi", back.season); assertFalse(back.hats); assertEquals("Mutlu yıllar!", back.seasonText)
    }

    @Test fun characterLockAndFon() {
        val t = Registry.putCharacter("{}", Registry.CharRow("dede", "DEDE", "", "Charon", 0, "", "", false, false, "", locked = true, fon = true))
        val r = Registry.characters(t).single()
        assertEquals(true, r.locked); assertEquals(true, r.fon)
    }
}
