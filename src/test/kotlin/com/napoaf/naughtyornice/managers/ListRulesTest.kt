package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.ListChange
import com.napoaf.naughtyornice.models.PlayerData
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ListRulesTest {

    private fun player(lives: Int, naughty: Boolean = false, nice: Boolean = false, rights: Boolean = false) =
        PlayerData(UUID.randomUUID(), "p", lives, eliminated = lives <= 0, naughty = naughty, nice = nice, votingRights = rights)

    // ---- who can be voted onto the Naughty List ----

    @Test
    fun greenAndYellowCanBeSelected() {
        assertTrue(ListRules.canBeVotedOntoNaughty(player(3)))
        assertTrue(ListRules.canBeVotedOntoNaughty(player(2)))
    }

    @Test
    fun answeringTheTriviaIsNotRequiredToBeSelected() {
        assertTrue(ListRules.canBeVotedOntoNaughty(player(3, rights = false)))
        assertTrue(ListRules.canBeVotedOntoNaughty(player(3, rights = true)))
    }

    @Test
    fun redEliminatedNiceAndAlreadyNaughtyCannotBeSelected() {
        assertFalse(ListRules.canBeVotedOntoNaughty(player(1)))
        assertFalse(ListRules.canBeVotedOntoNaughty(player(0)))
        assertFalse(ListRules.canBeVotedOntoNaughty(player(3, nice = true)))
        assertFalse(ListRules.canBeVotedOntoNaughty(player(3, naughty = true)))
        assertFalse(ListRules.canBeVotedOntoNaughty(player(2, naughty = true)))
    }

    // ---- admin adds ----

    @Test
    fun addToNaughtyFollowsTheSameRestrictions() {
        assertEquals(ListChange.OK, ListRules.addToNaughty(player(3)))
        assertEquals(ListChange.OK, ListRules.addToNaughty(player(2)))
        assertEquals(ListChange.RED_NOT_ALLOWED, ListRules.addToNaughty(player(1)))
        assertEquals(ListChange.ELIMINATED, ListRules.addToNaughty(player(0)))
        assertEquals(ListChange.NICE_LISTED, ListRules.addToNaughty(player(3, nice = true)))
        assertEquals(ListChange.UNCHANGED, ListRules.addToNaughty(player(3, naughty = true)))
    }

    @Test
    fun redPlayersCannotBeAddedToTheNiceList() {
        assertEquals(ListChange.RED_NOT_ALLOWED, ListRules.addToNice(player(1)))
    }

    @Test
    fun addToNiceAcceptsGreenAndYellowOnly() {
        assertEquals(ListChange.OK, ListRules.addToNice(player(3)))
        assertEquals(ListChange.OK, ListRules.addToNice(player(2)))
        assertEquals(ListChange.ELIMINATED, ListRules.addToNice(player(0)))
        assertEquals(ListChange.UNCHANGED, ListRules.addToNice(player(3, nice = true)))
    }

    // Not confirmed by the organizer: never switch lists silently.
    @Test
    fun naughtyPlayersAreNotSilentlyMovedToTheNiceList() {
        assertEquals(ListChange.NAUGHTY_LISTED, ListRules.addToNice(player(3, naughty = true)))
    }

    // ---- sunrise ----

    @Test
    fun sunriseRemovesOnlyNaughtyPlayers() {
        val naughtyA = player(3, naughty = true)
        val naughtyB = player(2, naughty = true)
        val normal = player(3)
        val nice = player(2, nice = true)
        val result = ListRules.naughtyToRemoveAtSunrise(listOf(naughtyA, normal, naughtyB, nice))
        assertEquals(setOf(naughtyA.uuid, naughtyB.uuid), result.map { it.uuid }.toSet())
    }

    @Test
    fun sunriseWithNobodyNaughtyRemovesNobody() {
        assertTrue(ListRules.naughtyToRemoveAtSunrise(listOf(player(3), player(2, nice = true))).isEmpty())
    }
}
