package com.napoaf.naughtyornice.models

/** Which kinds of death remove a life, per life color. */
data class DeathRules(
    val green: Set<LifeChangeCause>,
    val yellow: Set<LifeChangeCause>,
    val red: Set<LifeChangeCause>,
) {
    fun losesLife(color: LifeColor, cause: LifeChangeCause): Boolean = when (color) {
        LifeColor.GREEN -> cause in green
        LifeColor.YELLOW -> cause in yellow
        LifeColor.RED -> cause in red
        LifeColor.ELIMINATED -> false
    }

    companion object {
        /** Confirmed rules: greens lose a life from any death, yellows and reds only from PvP. */
        val DEFAULT = DeathRules(
            green = setOf(LifeChangeCause.DEATH_PVP, LifeChangeCause.DEATH_MOB, LifeChangeCause.DEATH_ENVIRONMENT),
            yellow = setOf(LifeChangeCause.DEATH_PVP),
            red = setOf(LifeChangeCause.DEATH_PVP),
        )
    }
}
