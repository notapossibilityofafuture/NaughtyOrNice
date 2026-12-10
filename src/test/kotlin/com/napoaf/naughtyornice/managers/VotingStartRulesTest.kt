package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.VotingStart
import kotlin.test.Test
import kotlin.test.assertEquals

class VotingStartRulesTest {

    @Test
    fun naughtyVoteOpensOnlyWhenTheSessionAllowsIt() {
        assertEquals(VotingStart.STARTED, VotingStartRules.naughty(true, alreadyOpen = false, otherVoteOpen = false))
        assertEquals(VotingStart.SESSION_DISABLED, VotingStartRules.naughty(false, alreadyOpen = false, otherVoteOpen = false))
        assertEquals(VotingStart.ALREADY_OPEN, VotingStartRules.naughty(true, alreadyOpen = true, otherVoteOpen = false))
        assertEquals(VotingStart.OTHER_VOTE_OPEN, VotingStartRules.naughty(true, alreadyOpen = false, otherVoteOpen = true))
    }

    @Test
    fun niceVoteOpensOnlyOnceAndOnlyInAllowedSessions() {
        assertEquals(VotingStart.STARTED, VotingStartRules.nice(true, alreadyOpen = false, alreadyDone = false, otherVoteOpen = false))
        assertEquals(VotingStart.SESSION_DISABLED, VotingStartRules.nice(false, alreadyOpen = false, alreadyDone = false, otherVoteOpen = false))
        assertEquals(VotingStart.ALREADY_DONE, VotingStartRules.nice(true, alreadyOpen = false, alreadyDone = true, otherVoteOpen = false))
        assertEquals(VotingStart.ALREADY_OPEN, VotingStartRules.nice(true, alreadyOpen = true, alreadyDone = true, otherVoteOpen = false))
        assertEquals(VotingStart.OTHER_VOTE_OPEN, VotingStartRules.nice(true, alreadyOpen = false, alreadyDone = false, otherVoteOpen = true))
    }
}
