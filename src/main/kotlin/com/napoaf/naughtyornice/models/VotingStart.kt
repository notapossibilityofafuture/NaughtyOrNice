package com.napoaf.naughtyornice.models

/** Result of trying to open a Naughty or Nice List voting session. */
enum class VotingStart {
    STARTED,
    /** The current session's profile does not allow this vote. */
    SESSION_DISABLED,
    ALREADY_OPEN,
    /** The Nice List vote happens only once. */
    ALREADY_DONE,
    /** Only one vote can be open at a time, because /vote has no way to choose. */
    OTHER_VOTE_OPEN,
}
