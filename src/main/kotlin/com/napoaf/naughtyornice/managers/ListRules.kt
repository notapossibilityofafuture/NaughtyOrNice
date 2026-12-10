package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.LifeColor
import com.napoaf.naughtyornice.models.ListChange
import com.napoaf.naughtyornice.models.PlayerData

/** Naughty/Nice List membership rules as pure functions (no Bukkit types, unit tested). */
object ListRules {

    /**
     * Who can be selected for the Naughty List. Having answered the trivia is NOT required:
     * anyone not on a list can be selected. Reds, eliminated players, Nice List members and players
     * already on the Naughty List cannot.
     */
    fun canBeVotedOntoNaughty(target: PlayerData): Boolean =
        !target.eliminated && target.color != LifeColor.RED && !target.nice && !target.naughty

    /**
     * Who can be selected for the Nice List by vote. Reds cannot be added (confirmed). Naughty List players
     * are NOT eligible: the organizer has not said whether they may become Nice, so no silent switch.
     */
    fun canBeVotedOntoNice(target: PlayerData): Boolean =
        !target.eliminated && target.color != LifeColor.RED && !target.nice && !target.naughty

    fun addToNaughty(data: PlayerData): ListChange = when {
        data.eliminated -> ListChange.ELIMINATED
        data.color == LifeColor.RED -> ListChange.RED_NOT_ALLOWED
        data.nice -> ListChange.NICE_LISTED
        data.naughty -> ListChange.UNCHANGED
        else -> ListChange.OK
    }

    fun addToNice(data: PlayerData): ListChange = when {
        data.eliminated -> ListChange.ELIMINATED
        data.color == LifeColor.RED -> ListChange.RED_NOT_ALLOWED
        data.naughty -> ListChange.NAUGHTY_LISTED
        data.nice -> ListChange.UNCHANGED
        else -> ListChange.OK
    }

    /** Naughty players who survive until sunrise are removed automatically. */
    fun naughtyToRemoveAtSunrise(players: Collection<PlayerData>): List<PlayerData> =
        players.filter { it.naughty }
}
