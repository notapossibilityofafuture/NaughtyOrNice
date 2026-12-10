package com.napoaf.naughtyornice.managers

import java.util.UUID
import kotlin.random.Random

/** Pure vote counting so it can be unit tested. */
object VoteTally {

    /** Targets of all votes, ignoring any vote a player somehow cast for themselves. */
    fun targetsExcludingSelfVotes(votes: Map<UUID, UUID>): List<UUID> =
        votes.filter { (voter, target) -> voter != target }.values.toList()

    /**
     * Returns up to [size] (player, votes) pairs, most voted first. Players that are not [eligible]
     * are ignored. Ties are broken randomly: the list is shuffled before a stable sort by votes.
     */
    fun select(
        votes: Collection<UUID>,
        eligible: (UUID) -> Boolean,
        size: Int,
        random: Random = Random.Default,
    ): List<Pair<UUID, Int>> {
        val counts = votes.filter(eligible).groupingBy { it }.eachCount()
        return counts.entries
            .map { it.key to it.value }
            .shuffled(random)
            .sortedByDescending { it.second }
            .take(size)
    }
}
