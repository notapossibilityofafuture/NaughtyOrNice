package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.NightPhase
import kotlin.math.pow

/** The custom night rules as pure functions (no Bukkit types, unit tested). Times are Minecraft ticks. */
object NightRules {

    const val DAY_LENGTH = 24000L
    const val MIDNIGHT = 18000L
    /** The midnight sequence only starts when the clock is this close after midnight. */
    const val TRIGGER_WINDOW = 400L
    /** Time of day below this value is daytime. */
    const val DAY_END = 12000L

    /**
     * Westminster Chimes (the full-hour melody) as note-block notes, 0 = F#3, 12 = F#4, 24 = F#5:
     * G#4 F#4 E4 B3 | E4 G#4 F#4 B3 | E4 F#4 G#4 E4 | G#4 E4 F#4 B3 | B3 F#4 G#4 E4
     */
    val WESTMINSTER_NOTES: List<Int> = listOf(14, 12, 10, 5, 10, 14, 12, 5, 10, 12, 14, 10, 14, 10, 12, 5, 5, 12, 14, 10)

    /** Sound pitch of a note-block note (0 -> 0.5, 12 -> 1.0, 24 -> 2.0). */
    fun pitch(note: Int): Float = 2.0.pow((note - 12) / 12.0).toFloat()

    /**
     * True the first time the clock reaches midnight on a day that has not been handled yet.
     * A server that starts late in the night skips that night's sequence instead of rewinding time.
     */
    fun shouldTriggerMidnight(timeOfDay: Long, day: Long, lastHandledDay: Long): Boolean =
        day > lastHandledDay && timeOfDay >= MIDNIGHT && timeOfDay < MIDNIGHT + TRIGGER_WINDOW

    /**
     * Players cannot sleep before the Westminster Chimes. Before midnight (RUNNING) the answer is no; if the
     * midnight sequence was missed (RUNNING after the window) beds work normally.
     */
    fun canSleep(phase: NightPhase, timeOfDay: Long): Boolean = when (phase) {
        NightPhase.TICKING, NightPhase.CHIMES -> false
        NightPhase.SLEEP_ALLOWED, NightPhase.TRIVIA, NightPhase.RELEASED -> true
        NightPhase.RUNNING -> timeOfDay >= MIDNIGHT + TRIGGER_WINDOW
    }

    /** The vanilla "everyone sleeps, skip the night" must be blocked while the sequence is active. */
    fun blocksVanillaSkip(phase: NightPhase): Boolean = when (phase) {
        NightPhase.TICKING, NightPhase.CHIMES, NightPhase.SLEEP_ALLOWED, NightPhase.TRIVIA -> true
        NightPhase.RUNNING, NightPhase.RELEASED -> false
    }

    /** Santa Bot appears when everyone is in bed. With nobody to count, nobody is "everyone". */
    fun allInBed(sleeping: List<Boolean>): Boolean = sleeping.isNotEmpty() && sleeping.all { it }

    /** The next multiple of a day: what a vanilla night skip sets the clock to. */
    fun nextSunrise(fullTime: Long): Long = (fullTime / DAY_LENGTH + 1) * DAY_LENGTH

    fun isSunrise(timeOfDay: Long): Boolean = timeOfDay < DAY_END
}
