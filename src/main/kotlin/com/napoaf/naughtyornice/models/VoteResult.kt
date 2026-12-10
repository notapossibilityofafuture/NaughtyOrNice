package com.napoaf.naughtyornice.models

enum class VoteResult {
    OK,
    DISABLED,
    CLOSED,
    NO_RIGHTS,
    ALREADY_VOTED,
    SELF_VOTE,
    VOTER_ELIMINATED,
    TARGET_ELIMINATED,
    TARGET_RED,
    /** Naughty vote: the target is on the Nice List. */
    TARGET_NICE,
    /** Naughty vote: the target is already on the Naughty List. */
    TARGET_ALREADY_NAUGHTY,
    /** Nice vote: the target is already on the Nice List. */
    TARGET_ALREADY_NICE,
    /** Nice vote: the target is on the Naughty List (not confirmed as eligible, so rejected). */
    TARGET_NAUGHTY,
}
