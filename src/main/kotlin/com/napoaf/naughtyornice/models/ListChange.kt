package com.napoaf.naughtyornice.models

/** Result of adding/removing a player to the Naughty or Nice List. */
enum class ListChange {
    OK,
    UNKNOWN,
    ELIMINATED,
    /** Reds cannot be on the Naughty List or the Nice List. */
    RED_NOT_ALLOWED,
    /** Nice List players cannot be put on the Naughty List. */
    NICE_LISTED,
    /** Naughty List players cannot be put on the Nice List (not confirmed by the organizer, so no silent switch). */
    NAUGHTY_LISTED,
    UNCHANGED,
}
