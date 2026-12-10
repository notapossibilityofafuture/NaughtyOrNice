package com.napoaf.naughtyornice.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class VotingRightsExpiryTest {

    @Test
    fun parsesKnownValuesIgnoringCaseAndSpaces() {
        assertEquals(VotingRightsExpiry.VOTING_END, VotingRightsExpiry.parse("voting-end"))
        assertEquals(VotingRightsExpiry.SUNRISE, VotingRightsExpiry.parse("SUNRISE"))
        assertEquals(VotingRightsExpiry.NEVER, VotingRightsExpiry.parse("  never "))
    }

    @Test
    fun unknownOrMissingValuesReturnNull() {
        assertNull(VotingRightsExpiry.parse("tomorrow"))
        assertNull(VotingRightsExpiry.parse(null))
    }
}
