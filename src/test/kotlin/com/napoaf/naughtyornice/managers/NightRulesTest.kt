package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.NightPhase
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NightRulesTest {

    // ---- the night stops at midnight ----

    @Test
    fun midnightTriggersOncePerDayInsideTheWindow() {
        assertFalse(NightRules.shouldTriggerMidnight(17999, day = 3, lastHandledDay = 2))
        assertTrue(NightRules.shouldTriggerMidnight(18000, day = 3, lastHandledDay = 2))
        assertTrue(NightRules.shouldTriggerMidnight(18399, day = 3, lastHandledDay = 2))
        assertFalse(NightRules.shouldTriggerMidnight(18400, day = 3, lastHandledDay = 2))
    }

    @Test
    fun aHandledDayDoesNotTriggerAgain() {
        assertFalse(NightRules.shouldTriggerMidnight(18000, day = 3, lastHandledDay = 3))
        assertTrue(NightRules.shouldTriggerMidnight(18000, day = 4, lastHandledDay = 3))
        assertTrue(NightRules.shouldTriggerMidnight(18000, day = 0, lastHandledDay = -1))
    }

    // ---- sleeping only after the chimes ----

    @Test
    fun nobodySleepsBeforeTheChimesFinish() {
        assertFalse(NightRules.canSleep(NightPhase.TICKING, 18000))
        assertFalse(NightRules.canSleep(NightPhase.CHIMES, 18000))
        // Before midnight the night is still running: too excited to sleep.
        assertFalse(NightRules.canSleep(NightPhase.RUNNING, 13000))
        assertFalse(NightRules.canSleep(NightPhase.RUNNING, 17999))
        assertFalse(NightRules.canSleep(NightPhase.RUNNING, 18200))
    }

    @Test
    fun afterTheChimesPlayersCanSleep() {
        assertTrue(NightRules.canSleep(NightPhase.SLEEP_ALLOWED, 18000))
        assertTrue(NightRules.canSleep(NightPhase.TRIVIA, 18000))
        assertTrue(NightRules.canSleep(NightPhase.RELEASED, 18000))
    }

    @Test
    fun aMissedMidnightSequenceDoesNotLockTheBeds() {
        assertTrue(NightRules.canSleep(NightPhase.RUNNING, 18400))
        assertTrue(NightRules.canSleep(NightPhase.RUNNING, 23000))
    }

    // ---- the night cannot end until everyone slept and answered ----

    @Test
    fun vanillaNightSkipIsBlockedWhileTheSequenceIsActive() {
        for (phase in listOf(NightPhase.TICKING, NightPhase.CHIMES, NightPhase.SLEEP_ALLOWED, NightPhase.TRIVIA)) {
            assertTrue(NightRules.blocksVanillaSkip(phase), phase.name)
        }
        assertFalse(NightRules.blocksVanillaSkip(NightPhase.RUNNING))
        assertFalse(NightRules.blocksVanillaSkip(NightPhase.RELEASED))
    }

    @Test
    fun everyoneInBedNeedsAtLeastOnePlayerAndAllSleeping() {
        assertFalse(NightRules.allInBed(emptyList()))
        assertTrue(NightRules.allInBed(listOf(true)))
        assertTrue(NightRules.allInBed(listOf(true, true, true)))
        assertFalse(NightRules.allInBed(listOf(true, false, true)))
    }

    // ---- sunrise follows normal Minecraft time ----

    @Test
    fun nextSunriseIsTheNextMultipleOfADay() {
        assertEquals(24000L, NightRules.nextSunrise(18000))
        assertEquals(72000L, NightRules.nextSunrise(48000 + 18000))
        assertEquals(48000L, NightRules.nextSunrise(24000))
    }

    @Test
    fun daytimeIsSunriseAndNightIsNot() {
        assertTrue(NightRules.isSunrise(0))
        assertTrue(NightRules.isSunrise(11999))
        assertFalse(NightRules.isSunrise(12000))
        assertFalse(NightRules.isSunrise(18000))
    }

    // ---- Westminster Chimes ----

    @Test
    fun westminsterMelodyHasTwentyNotesAllPlayable() {
        assertEquals(20, NightRules.WESTMINSTER_NOTES.size)
        assertTrue(NightRules.WESTMINSTER_NOTES.all { it in 0..24 })
    }

    @Test
    fun pitchFollowsNoteBlockScale() {
        assertEquals(0.5f, NightRules.pitch(0), 0.001f)
        assertEquals(1.0f, NightRules.pitch(12), 0.001f)
        assertEquals(2.0f, NightRules.pitch(24), 0.001f)
    }
}
