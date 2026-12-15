package com.erhanyaman.sari

import com.erhanyaman.sari.data.TrackerState
import com.erhanyaman.sari.data.WeightEntry
import com.erhanyaman.sari.data.Workout
import com.erhanyaman.sari.license.LicenseEngine
import com.erhanyaman.sari.live.ChipDefaults
import com.erhanyaman.sari.premium.PremiumRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackersPremiumTest {
    private val day = 86_400_000L

    @Test fun progressAndRoundTrip() {
        val s = TrackerState(weights = listOf(WeightEntry(1, 86.0), WeightEntry(2, 83.8)), startKg = 86.0, targetKg = 75.0, waterGoal = 9)
        assertEquals(0.2f, s.progress, 0.01f)
        val back = TrackerState.fromJson(TrackerState.toJson(s))
        assertEquals(s, back)
        assertEquals(TrackerState(), TrackerState.fromJson("bozuk"))
    }

    @Test fun streakCountsConsecutiveDays() {
        val now = 1_800_000_000_000L
        val s = TrackerState(workouts = listOf(Workout(now - 2 * day, "a", ""), Workout(now - day, "b", ""), Workout(now, "c", ""), Workout(now - 5 * day, "d", "")))
        assertEquals(3, s.streak(now))
        val noToday = TrackerState(workouts = listOf(Workout(now - day, "b", ""), Workout(now - 2 * day, "a", "")))
        assertEquals(2, noToday.streak(now))
    }

    @Test fun premiumOnlyForProAndUnlimited() {
        fun st(valid: Boolean, plan: String) = LicenseEngine.Status(valid, "", plan)
        assertTrue(PremiumRules.isPremium(st(true, "sinirsiz")))
        assertTrue(PremiumRules.isPremium(st(true, "yillik")))
        assertFalse(PremiumRules.isPremium(st(true, "gunluk")))
        assertFalse(PremiumRules.isPremium(st(false, "sinirsiz")))
        assertTrue(PremiumRules.canUse(ChipDefaults.DEDE, st(false, "")))
        assertFalse(PremiumRules.canUse(ChipDefaults.DOKTOR, st(false, "")))
        assertTrue(PremiumRules.canUse(ChipDefaults.DOKTOR, st(true, "haftalik")))
    }
}
