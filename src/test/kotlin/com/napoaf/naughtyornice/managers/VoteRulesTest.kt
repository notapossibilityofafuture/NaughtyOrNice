package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.PlayerData
import com.napoaf.naughtyornice.models.VoteResult
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class VoteRulesTest {

    private fun player(lives: Int, naughty: Boolean = false, nice: Boolean = false, rights: Boolean = false) =
        PlayerData(UUID.randomUUID(), "p", lives, eliminated = lives <= 0, naughty = naughty, nice = nice, votingRights = rights)

    private fun vote(
        voter: PlayerData,
        target: PlayerData,
        enabled: Boolean = true,
        open: Boolean = true,
        already: Boolean = false,
    ) = VoteRules.validate(enabled, open, voter, target, already)

    private val voter get() = player(3, rights = true)

    @Test
    fun validVoteIsAccepted() {
        assertEquals(VoteResult.OK, vote(voter, player(3)))
        assertEquals(VoteResult.OK, vote(voter, player(2)))
    }

    // The target does not need voting rights: anyone not on a list can be selected.
    @Test
    fun targetDoesNotNeedVotingRights() {
        assertEquals(VoteResult.OK, vote(voter, player(3, rights = false)))
    }

    @Test
    fun playersWithoutVotingRightsCannotVote() {
        assertEquals(VoteResult.NO_RIGHTS, vote(player(3, rights = false), player(3)))
    }

    @Test
    fun votingMustBeEnabledAndOpen() {
        assertEquals(VoteResult.DISABLED, vote(voter, player(3), enabled = false))
        assertEquals(VoteResult.CLOSED, vote(voter, player(3), open = false))
    }

    @Test
    fun eliminatedPlayersCannotVote() {
        assertEquals(VoteResult.VOTER_ELIMINATED, vote(player(0, rights = true), player(3)))
    }

    @Test
    fun onlyOneVotePerPlayer() {
        assertEquals(VoteResult.ALREADY_VOTED, vote(voter, player(3), already = true))
    }

    // Self-voting is impossible, for any color, even with voting rights.
    @Test
    fun selfVotingIsImpossible() {
        for (lives in 1..3) {
            val me = player(lives, rights = true)
            assertEquals(VoteResult.SELF_VOTE, vote(me, me))
        }
    }

    @Test
    fun invalidTargetsAreRejected() {
        assertEquals(VoteResult.TARGET_RED, vote(voter, player(1)))
        assertEquals(VoteResult.TARGET_ELIMINATED, vote(voter, player(0)))
        assertEquals(VoteResult.TARGET_NICE, vote(voter, player(3, nice = true)))
        assertEquals(VoteResult.TARGET_ALREADY_NAUGHTY, vote(voter, player(3, naughty = true)))
    }

    @Test
    fun redPlayersWithRightsCanVoteForOthers() {
        assertEquals(VoteResult.OK, vote(player(1, rights = true), player(3)))
    }

    // validate() and ListRules.canBeVotedOntoNaughty() must never disagree about targets.
    @Test
    fun voteValidationMatchesTargetEligibility() {
        for (lives in 0..3) for (naughty in listOf(false, true)) for (nice in listOf(false, true)) {
            val target = player(lives, naughty = naughty, nice = nice)
            val accepted = vote(voter, target) == VoteResult.OK
            assertEquals(ListRules.canBeVotedOntoNaughty(target), accepted, "lives=$lives naughty=$naughty nice=$nice")
        }
    }
}
