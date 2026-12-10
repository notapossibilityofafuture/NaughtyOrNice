package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.PlayerData
import com.napoaf.naughtyornice.models.VoteResult
import java.util.UUID
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NiceVoteRulesTest {

    private fun player(lives: Int, naughty: Boolean = false, nice: Boolean = false, niceRights: Boolean = false, rights: Boolean = false) =
        PlayerData(
            UUID.randomUUID(), "p", lives, eliminated = lives <= 0, naughty = naughty, nice = nice,
            votingRights = rights, niceVotingRights = niceRights,
        )

    private fun vote(
        voter: PlayerData,
        target: PlayerData,
        open: Boolean = true,
        already: Boolean = false,
        allowSelf: Boolean = false,
    ) = VoteRules.validateNice(open, voter, target, already, allowSelf)

    private val voter get() = player(3, niceRights = true)

    @Test
    fun validNiceVoteIsAccepted() {
        assertEquals(VoteResult.OK, vote(voter, player(3)))
        assertEquals(VoteResult.OK, vote(voter, player(2)))
    }

    // Only players who answered the Nice List trivia correctly can vote.
    @Test
    fun onlyNiceTriviaWinnersCanVote() {
        assertEquals(VoteResult.NO_RIGHTS, vote(player(3, niceRights = false), player(3)))
        // Naughty List voting rights do not count for the Nice List vote.
        assertEquals(VoteResult.NO_RIGHTS, vote(player(3, rights = true), player(3)))
    }

    @Test
    fun voteMustBeOpenAndVoterAliveAndNotRepeated() {
        assertEquals(VoteResult.CLOSED, vote(voter, player(3), open = false))
        assertEquals(VoteResult.VOTER_ELIMINATED, vote(player(0, niceRights = true), player(3)))
        assertEquals(VoteResult.ALREADY_VOTED, vote(voter, player(3), already = true))
    }

    @Test
    fun redPlayersCannotBeVotedOntoTheNiceList() {
        assertEquals(VoteResult.TARGET_RED, vote(voter, player(1)))
    }

    @Test
    fun otherInvalidTargetsAreRejected() {
        assertEquals(VoteResult.TARGET_ELIMINATED, vote(voter, player(0)))
        assertEquals(VoteResult.TARGET_ALREADY_NICE, vote(voter, player(3, nice = true)))
        assertEquals(VoteResult.TARGET_NAUGHTY, vote(voter, player(3, naughty = true)))
    }

    // Pending organizer confirmation: self-voting is configurable and off by default.
    @Test
    fun selfVoteDependsOnTheConfigOption() {
        val me = player(3, niceRights = true)
        assertEquals(VoteResult.SELF_VOTE, vote(me, me, allowSelf = false))
        assertEquals(VoteResult.OK, vote(me, me, allowSelf = true))
    }

    @Test
    fun redVotersWithRightsCanVoteForOthers() {
        assertEquals(VoteResult.OK, vote(player(1, niceRights = true), player(3)))
    }

    @Test
    fun voteValidationMatchesNiceEligibility() {
        for (lives in 0..3) for (naughty in listOf(false, true)) for (nice in listOf(false, true)) {
            val target = player(lives, naughty = naughty, nice = nice)
            assertEquals(
                ListRules.canBeVotedOntoNice(target),
                vote(voter, target) == VoteResult.OK,
                "lives=$lives naughty=$naughty nice=$nice",
            )
        }
    }

    @Test
    fun niceEligibilityExcludesRedEliminatedNaughtyAndNice() {
        assertTrue(ListRules.canBeVotedOntoNice(player(3)))
        assertTrue(ListRules.canBeVotedOntoNice(player(2)))
        assertFalse(ListRules.canBeVotedOntoNice(player(1)))
        assertFalse(ListRules.canBeVotedOntoNice(player(0)))
        assertFalse(ListRules.canBeVotedOntoNice(player(3, naughty = true)))
        assertFalse(ListRules.canBeVotedOntoNice(player(3, nice = true)))
    }

    // The three Nice List members are the three most voted; ties are broken randomly.
    @Test
    fun threeMostVotedPlayersAreSelected() {
        val ids = List(5) { UUID.randomUUID() }
        val votes = ids[0].let { a ->
            List(5) { a } + List(4) { ids[1] } + List(3) { ids[2] } + List(2) { ids[3] } + List(1) { ids[4] }
        }
        val result = VoteTally.select(votes, { true }, 3)
        assertEquals(listOf(ids[0], ids[1], ids[2]), result.map { it.first })
    }

    @Test
    fun tiesForTheLastNiceSpotAreRandom() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID(); val c = UUID.randomUUID()
        val d = UUID.randomUUID(); val e = UUID.randomUUID()
        val votes = List(5) { a } + List(4) { b } + List(2) { c } + List(2) { d } + List(2) { e }
        val lastSpot = mutableSetOf<UUID>()
        for (seed in 0 until 80) {
            val result = VoteTally.select(votes, { true }, 3, Random(seed)).map { it.first }
            assertEquals(listOf(a, b), result.take(2))
            lastSpot += result[2]
        }
        assertEquals(setOf(c, d, e), lastSpot)
    }

    @Test
    fun selfVotesCountOnlyWhenAllowed() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID()
        val votesByVoter = linkedMapOf(a to a, b to a)
        assertEquals(listOf(a), VoteTally.targetsExcludingSelfVotes(votesByVoter))
        assertEquals(2, votesByVoter.values.toList().size) // allowed: both votes count
    }
}
