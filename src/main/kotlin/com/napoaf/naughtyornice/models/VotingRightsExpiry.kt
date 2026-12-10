package com.napoaf.naughtyornice.models

/**
 * When voting rights earned from trivia are lost. NOT confirmed by the organizer, so it is configurable.
 * VOTING_END: when the voting session closes. SUNRISE: at the next sunrise. NEVER: only admins clear them.
 */
enum class VotingRightsExpiry(val configValue: String) {
    VOTING_END("voting-end"),
    SUNRISE("sunrise"),
    NEVER("never");

    companion object {
        fun parse(raw: String?): VotingRightsExpiry? =
            entries.firstOrNull { it.configValue.equals(raw?.trim(), ignoreCase = true) }
    }
}
