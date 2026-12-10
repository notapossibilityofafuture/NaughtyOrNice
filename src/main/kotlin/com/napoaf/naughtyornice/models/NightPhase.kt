package com.napoaf.naughtyornice.models

/** Where the custom night is. Persisted by name, so do not rename entries. */
enum class NightPhase {
    /** Time flows normally; the midnight sequence has not started. */
    RUNNING,
    /** Time is held at midnight and the clock ticks. Nobody can sleep. */
    TICKING,
    /** Westminster Chimes are playing. Nobody can sleep yet. */
    CHIMES,
    /** Chimes are over: players may go to bed. Waiting until everyone is in bed. */
    SLEEP_ALLOWED,
    /** Everyone is in bed. Santa Bot trivia runs; the night cannot end until it is completed. */
    TRIVIA,
    /** Trivia is done and the hold is lifted; time flows again until sunrise. */
    RELEASED;

    companion object {
        fun parse(raw: String?): NightPhase? = entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}
