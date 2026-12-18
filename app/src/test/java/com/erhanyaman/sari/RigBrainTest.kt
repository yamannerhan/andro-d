package com.erhanyaman.sari

import com.erhanyaman.sari.ui.rig.RigBrain
import com.erhanyaman.sari.ui.rig.RigMood
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RigBrainTest {
    @Test fun moodFromText() {
        assertEquals(RigMood.LAUGH, RigMood.fromNormalized("hahaha cok komik"))
        assertEquals(RigMood.SURPRISE, RigMood.fromNormalized("oha yok artik"))
        assertEquals(RigMood.NORMAL, RigMood.fromNormalized("bugun hava guzel"))
    }

    @Test fun visemes() {
        assertEquals("a", RigMood.viseme('a')); assertEquals("o", RigMood.viseme('ü')); assertEquals("", RigMood.viseme('m'))
    }

    @Test fun mouthMovesOnlyWhileSpeaking() {
        val b = RigBrain(setOf("normal", "laugh"), setOf("open", "fist"), listOf("pose_x"), setOf("dots"), listOf("open"), "")
        val silent = b.frame(1000, 0.5f, false, "merhaba", "merhaba")
        assertEquals("", silent.mouth)
        var opened = false
        val text = "merhaba nasilsin bugun"
        for (t in 1100L..3000L step 33) { if (b.frame(t, 0.5f, true, text, "merhaba").mouth.isNotEmpty()) opened = true }
        assertTrue(opened)
    }

    @Test fun moodPicksAvailableHead() {
        val b = RigBrain(setOf("normal", "biglaugh"), emptySet(), emptyList(), emptySet(), emptyList(), "")
        assertEquals("biglaugh", b.headFor(RigMood.LAUGH))
        assertEquals("normal", b.headFor(RigMood.SAD))
    }

    @Test fun idlePoseAppearsAndEnds() {
        val b = RigBrain(setOf("normal"), emptySet(), listOf("pose_x"), emptySet(), emptyList(), "")
        var seen = false
        for (t in 0L..60_000L step 50) { if (b.frame(t, 0f, false, "", "").pose != null) seen = true }
        assertTrue(seen)
    }
}
