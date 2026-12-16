package com.erhanyaman.sari

import com.erhanyaman.sari.data.Season
import com.erhanyaman.sari.data.Sounds
import com.erhanyaman.sari.live.ChipDefaults
import com.erhanyaman.sari.live.FonRules
import com.erhanyaman.sari.live.RemoteChars
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class Release47Test {
    private fun cal(m: Int, d: Int) = Calendar.getInstance().apply { set(2026, m - 1, d) }

    @Test fun seasonByDate() {
        assertEquals("yilbasi", Season.byDate(cal(12, 20)))
        assertEquals("yilbasi", Season.byDate(cal(1, 3)))
        assertEquals("kis", Season.byDate(cal(1, 20)))
        assertEquals("ilkbahar", Season.byDate(cal(4, 1)))
        assertEquals("yaz", Season.byDate(cal(7, 1)))
        assertEquals("sonbahar", Season.byDate(cal(10, 1)))
    }

    @Test fun seasonFromConfig() {
        val s = Season.parse("""{"season":{"mode":"bayram","hats":true,"text":"Bayramınız kutlu olsun"}}""", cal(12, 20))
        assertEquals("bayram", s.kind); assertTrue(s.hats); assertEquals("Bayramınız kutlu olsun", s.text)
        val c = Season.parse("""{"season":{"mode":"kis","text":"x","color":"#FFD54F","size":22}}""")
        assertEquals(0xFFFFD54F, c.color); assertEquals(22, c.size); assertFalse(c.hats)
        assertEquals("kapali", Season.parse("""{"season":{"mode":"kapali"}}""").kind)
        val y = Season.parse("""{"season":{"mode":"auto","hats":false}}""", cal(12, 25))
        assertEquals("yilbasi", y.kind); assertFalse(y.hats)
        assertTrue(Season.parse("", cal(12, 25)).hats)
    }

    @Test fun fonPermissionAndLock() {
        assertTrue(FonRules.allowed(ChipDefaults.DEDE)); assertTrue(FonRules.allowed(ChipDefaults.COCUK)); assertFalse(FonRules.allowed(ChipDefaults.ERHAN))
        val list = RemoteChars.apply("""{"characters":[{"id":"erhan","fon":true},{"id":"dede","fon":false,"locked":true}]}""")
        assertTrue(FonRules.allowed(list.first { it.id == "erhan" }))
        val dede = list.first { it.id == "dede" }
        assertFalse(FonRules.allowed(dede)); assertTrue(dede.locked)
    }

    @Test fun fonSoundsAreSeparate() {
        val l = Sounds.parse("""{"sounds":[{"id":"a","chip":"dede","label":"ney","file":"sounds/a.mp3","kind":"fon"},{"id":"b","chip":"dede","label":"davul","file":"sounds/b.mp3"}]}""")
        assertEquals(listOf("fon", "efekt"), l.map { it.kind })
    }
}
