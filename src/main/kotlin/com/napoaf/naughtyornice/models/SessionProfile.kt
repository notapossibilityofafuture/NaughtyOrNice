package com.napoaf.naughtyornice.models

/** What the current session allows. More fields come with later phases (rewards, Red Winter...). */
data class SessionProfile(
    val naughtyVoting: Boolean,
    val niceVoting: Boolean,
    /** How fast snow accumulates compared with normal (1.0). */
    val snowMultiplier: Double = 1.0,
) {
    companion object {
        /**
         * Defaults from the organizer's rules. Session 1: Naughty voting. Session 2: Naughty voting plus
         * the one-time Nice List vote. Session 3: no voting at all and faster snow (the factor, 2.0, is a
         * placeholder: the organizer only said "increased").
         */
        fun defaultFor(session: Int): SessionProfile = when (session) {
            1 -> SessionProfile(naughtyVoting = true, niceVoting = false, snowMultiplier = 1.0)
            2 -> SessionProfile(naughtyVoting = true, niceVoting = true, snowMultiplier = 1.0)
            else -> SessionProfile(naughtyVoting = false, niceVoting = false, snowMultiplier = 2.0)
        }
    }
}
