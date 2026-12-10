package com.napoaf.naughtyornice.models

import java.util.UUID

data class PlayerData(
    val uuid: UUID,
    val name: String,
    val lives: Int,
    val eliminated: Boolean = false,
    val naughty: Boolean = false,
    val nice: Boolean = false,
    /** Right to vote for the Naughty List (earned from the nightly trivia). */
    val votingRights: Boolean = false,
    /** Epoch millis when the player joined the Naughty List, 0 when not on it. */
    val naughtySince: Long = 0L,
    /** Right to vote for the Nice List (earned from the Nice List trivia). */
    val niceVotingRights: Boolean = false,
) {
    val color: LifeColor
        get() = if (eliminated) LifeColor.ELIMINATED else LifeColor.fromLives(lives)
}
