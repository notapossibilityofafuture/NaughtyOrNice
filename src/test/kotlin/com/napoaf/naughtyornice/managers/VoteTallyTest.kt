package com.napoaf.naughtyornice.managers

import java.util.UUID
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VoteTallyTest {

    private val a = UUID.randomUUID()
    private val b = UUID.randomUUID()
    private val c = UUID.randomUUID()
    private val d = UUID.randomUUID()

    private fun votes(vararg pairs: Pair<UUID, Int>): List<UUID> = pairs.flatMap { (id, n) -> List(n) { id } }

    @Test
    fun selfVotesAreIgnoredWhenCounting() {
        val votesByVoter = linkedMapOf(a to a, b to a, c to a, d to b)
        assertEquals(listOf(a, a, b), VoteTally.targetsExcludingSelfVotes(votesByVoter))
        val result = VoteTally.select(VoteTally.targetsExcludingSelfVotes(votesByVoter), { true }, 3)
        assertEquals(listOf(a to 2, b to 1), result)
    }

    @Test
    fun picksTheMostVotedPlayersInOrder() {
        val result = VoteTally.select(votes(a to 4, b to 3, c to 2, d to 1), { true }, 3)
        assertEquals(listOf(a to 4, b to 3, c to 2), result)
    }

    @Test
    fun ignoresIneligiblePlayers() {
        // a would win, but it is red (not eligible).
        val result = VoteTally.select(votes(a to 5, b to 2, c to 1), { it != a }, 3)
        assertEquals(listOf(b to 2, c to 1), result)
    }

    @Test
    fun returnsFewerPlayersWhenFewerWereVoted() {
        assertEquals(listOf(a to 1), VoteTally.select(votes(a to 1), { true }, 3))
        assertTrue(VoteTally.select(emptyList(), { true }, 3).isEmpty())
    }

    @Test
    fun tiesAreBrokenRandomlyAmongTiedPlayersOnly() {
        val chosen = mutableSetOf<UUID>()
        for (seed in 0 until 60) {
            val result = VoteTally.select(votes(a to 3, b to 2, c to 2, d to 2), { true }, 2, Random(seed))
            assertEquals(a, result[0].first) // clear winner is always first
            assertTrue(result[1].first in setOf(b, c, d))
            chosen += result[1].first
        }
        assertEquals(setOf(b, c, d), chosen) // every tied player can be picked
    }
}
