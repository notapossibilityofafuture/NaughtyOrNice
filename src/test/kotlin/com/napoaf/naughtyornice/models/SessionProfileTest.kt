package com.napoaf.naughtyornice.models

import kotlin.test.Test
import kotlin.test.assertEquals

class SessionProfileTest {

    @Test
    fun session1HasNaughtyVotingOnly() {
        assertEquals(SessionProfile(naughtyVoting = true, niceVoting = false, snowMultiplier = 1.0), SessionProfile.defaultFor(1))
    }

    @Test
    fun session2AddsTheOneTimeNiceVote() {
        assertEquals(SessionProfile(naughtyVoting = true, niceVoting = true, snowMultiplier = 1.0), SessionProfile.defaultFor(2))
    }

    @Test
    fun session3HasNoVotingAndFasterSnow() {
        assertEquals(SessionProfile(naughtyVoting = false, niceVoting = false, snowMultiplier = 2.0), SessionProfile.defaultFor(3))
    }

    @Test
    fun snowIsFasterInSession3ThanInTheOthers() {
        assertEquals(true, SessionProfile.defaultFor(3).snowMultiplier > SessionProfile.defaultFor(1).snowMultiplier)
        assertEquals(SessionProfile.defaultFor(1).snowMultiplier, SessionProfile.defaultFor(2).snowMultiplier)
    }
}
