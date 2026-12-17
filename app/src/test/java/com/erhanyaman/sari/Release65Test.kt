package com.erhanyaman.sari

import com.erhanyaman.sari.data.Personal
import com.erhanyaman.sari.live.Cues
import com.erhanyaman.sari.live.Narration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class Release65Test {
    @Test fun dayiCallsEveryoneGardas() {
        assertEquals("Gardaş", Personal.addressFor(mapOf("name" to "Erhan", "hitap" to "Efendim"), emptyMap(), "dayi", "Erhan"))
        assertFalse(Personal.FORMS["dayi"]!!.fields.any { it.key == "hitap" })
    }

    @Test fun asksContinueDetected() {
        assertTrue(Narration.asksContinue("Kurt kapıyı çaldı. Devam edeyim mi?"))
        assertTrue(Narration.asksContinue("Buraya kadar böyle. Devam etmemi ister misin?"))
        assertFalse(Narration.asksContinue("Tamam, hikâyemiz burada bitti."))
    }

    @Test fun cuesFindEmotion() {
        assertEquals("kahkaha", Cues.find("HAHAHA oğlum sen ne diyorsun")!!.synth)
        assertEquals("osurma", Cues.find("pırt! pardon gardaş")!!.synth)
        assertNotNull(Cues.find("Ulan bu ne iş"))
        assertNull(Cues.find("Bugün hava güzel."))
        data class S(val id: String, val mood: String, val label: String)
        val items = listOf(S("a", "sevinç", "gulus"), S("b", "", "yok-ya"), S("c", "hüzün", "x"))
        assertEquals("a", Cues.pick(Cues.find("hahaha")!!, items, { it.mood }, { it.label }, emptySet(), { it.id })!!.id)
        assertEquals("b", Cues.pick(Cues.find("yok ya!")!!, items, { it.mood }, { it.label }, emptySet(), { it.id })!!.id)
    }
}
