package com.erhanyaman.sari

import com.erhanyaman.sari.data.OpeningMusic
import com.erhanyaman.sari.data.Occasions
import com.erhanyaman.sari.live.Narration
import com.erhanyaman.sari.live.Story
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class OccasionsTest {
    private fun cal(y: Int, m: Int, d: Int) = Calendar.getInstance().apply { set(y, m - 1, d) }
    private val def = Occasions.Config(true, Occasions.DEFAULTS)

    @Test fun activeOneWithoutDates() {
        assertEquals("yilbasi", Occasions.today(def, cal(2026, 12, 17))?.id)   // varsayilan: Yilbasi aktif
        val c = Occasions.parse("""{"opening":{"on":true,"items":[{"id":"noel","name":"Noel","from":"","to":"","music":"builtin:noel","on":false},{"id":"23nisan","name":"23 Nisan","from":"","to":"","music":"builtin:cocuk","on":true}]}}""")
        assertEquals("23nisan", Occasions.today(c, cal(2026, 12, 17))?.id)
        assertNull(Occasions.today(Occasions.Config(false, Occasions.DEFAULTS), cal(2026, 12, 25)))
    }

    @Test fun adminConfigOverrides() {
        val c = Occasions.parse("""{"opening":{"on":true,"items":[{"id":"x","name":"Anneler Günü","from":"2027-05-09","to":"2027-05-09","music":"y_123","on":true}]}}""")
        assertEquals("x", Occasions.today(c, cal(2027, 5, 9))?.id)
        assertNull(Occasions.today(c, cal(2026, 12, 25)))      // yonetici listesi varsayilanlarin yerine gecer
    }

    @Test fun builtinMusicIsShort() {
        listOf("noel", "yilbasi", "bayram", "milli", "cocuk", "sevgi").forEach {
            val p = OpeningMusic.pcm(it); assertNotNull(it, p)
            val sec = p!!.size / 48000.0
            assertTrue("$it $sec sn", sec in 2.0..12.0)
        }
    }

    @Test fun storyLengthAndTrigger() {
        assertTrue(Story.length("kısa bir hikaye anlat").startsWith("KISA"))
        assertTrue(Story.length("dede uzun bir masal anlat").startsWith("UZUN"))
        assertTrue(Narration.isStory("kısa bir hikaye anlat"))
        assertFalse(Narration.isStory("bugün hava nasıl"))
    }
}
