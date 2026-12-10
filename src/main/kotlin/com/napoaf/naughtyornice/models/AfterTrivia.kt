package com.napoaf.naughtyornice.models

/**
 * What happens when the trivia is completed. PENDING organizer confirmation, so it is configurable.
 * SKIP_TO_SUNRISE: the night ends at once (players are woken up). RELEASE: the hold is lifted and the
 * normal sleeping/time rules finish the night.
 */
enum class AfterTrivia(val configValue: String) {
    SKIP_TO_SUNRISE("skip-to-sunrise"),
    RELEASE("release");

    companion object {
        fun parse(raw: String?): AfterTrivia? =
            entries.firstOrNull { it.configValue.equals(raw?.trim(), ignoreCase = true) }
    }
}
