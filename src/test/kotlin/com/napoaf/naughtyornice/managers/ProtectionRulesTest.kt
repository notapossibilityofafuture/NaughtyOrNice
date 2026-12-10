package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.AttackVerdict
import com.napoaf.naughtyornice.models.PlayerData
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class ProtectionRulesTest {

    private fun player(lives: Int, naughty: Boolean = false, nice: Boolean = false) =
        PlayerData(UUID.randomUUID(), "p", lives, eliminated = lives <= 0, naughty = naughty, nice = nice)

    private fun check(attacker: PlayerData, victim: PlayerData, retaliating: Boolean = false) =
        ProtectionRules.evaluate(attacker, victim, retaliating)

    private val green get() = player(3)
    private val yellow get() = player(2)
    private val red get() = player(1)
    private val naughtyGreen get() = player(3, naughty = true)
    private val naughtyYellow get() = player(2, naughty = true)

    // Green players cannot initiate attacks or kill anyone.
    @Test
    fun greenCannotAttackAnyone() {
        for (victim in listOf(green, yellow, red, naughtyGreen)) {
            assertEquals(AttackVerdict.BLOCKED_GREEN_ATTACKER, check(green, victim))
        }
    }

    @Test
    fun yellowAttacksYellowAndRedButNotGreen() {
        assertEquals(AttackVerdict.ALLOWED_YELLOW_ATTACKER, check(yellow, yellow))
        assertEquals(AttackVerdict.ALLOWED_YELLOW_ATTACKER, check(yellow, red))
        assertEquals(AttackVerdict.BLOCKED_YELLOW_VS_GREEN, check(yellow, green))
    }

    @Test
    fun redAttacksEveryoneExceptNice() {
        for (victim in listOf(green, yellow, red, naughtyGreen)) {
            assertEquals(AttackVerdict.ALLOWED_RED_ATTACKER, check(red, victim))
        }
    }

    // Naughty List players lose color protection: yellow and red can attack them, green still cannot.
    @Test
    fun naughtyVictimsLoseColorProtection() {
        assertEquals(AttackVerdict.ALLOWED_NAUGHTY_VICTIM, check(yellow, naughtyGreen))
        assertEquals(AttackVerdict.ALLOWED_YELLOW_ATTACKER, check(yellow, naughtyYellow))
        assertEquals(AttackVerdict.ALLOWED_RED_ATTACKER, check(red, naughtyGreen))
        assertEquals(AttackVerdict.BLOCKED_GREEN_ATTACKER, check(green, naughtyGreen))
    }

    // Nice List immunity beats everything, including self-defense and spectator handling.
    @Test
    fun niceListIsImmuneToEveryone() {
        for (nice in listOf(player(3, nice = true), player(2, nice = true), player(1, nice = true))) {
            assertEquals(AttackVerdict.BLOCKED_NICE, check(green, nice))
            assertEquals(AttackVerdict.BLOCKED_NICE, check(yellow, nice))
            assertEquals(AttackVerdict.BLOCKED_NICE, check(red, nice))
            assertEquals(AttackVerdict.BLOCKED_NICE, check(naughtyGreen, nice))
            assertEquals(AttackVerdict.BLOCKED_NICE, check(naughtyGreen, nice, retaliating = true))
            assertEquals(AttackVerdict.BLOCKED_NICE, check(player(0), nice))
        }
        assertEquals(AttackVerdict.BLOCKED_NICE, check(red, PlayerData(UUID.randomUUID(), "p", 0, eliminated = true, nice = true)))
    }

    // A Naughty List player can kill anyone who attacked them in the window, regardless of colors.
    @Test
    fun naughtyPlayerCanDefendAgainstAnyColor() {
        for (aggressor in listOf(green, yellow, red, naughtyYellow)) {
            assertEquals(AttackVerdict.ALLOWED_SELF_DEFENSE, check(naughtyGreen, aggressor, retaliating = true))
            assertEquals(AttackVerdict.ALLOWED_SELF_DEFENSE, check(naughtyYellow, aggressor, retaliating = true))
        }
    }

    // Outside the window (or without being hit) the normal rules apply again.
    @Test
    fun naughtyPlayerCannotInitiateAttacks() {
        assertEquals(AttackVerdict.BLOCKED_GREEN_ATTACKER, check(naughtyGreen, yellow, retaliating = false))
        assertEquals(AttackVerdict.BLOCKED_YELLOW_VS_GREEN, check(naughtyYellow, green, retaliating = false))
    }

    // Only Naughty List players get the self-defense exception.
    @Test
    fun selfDefenseIsNotAvailableToOthers() {
        assertEquals(AttackVerdict.BLOCKED_GREEN_ATTACKER, check(green, yellow, retaliating = true))
        assertEquals(AttackVerdict.BLOCKED_YELLOW_VS_GREEN, check(yellow, green, retaliating = true))
    }

    @Test
    fun eliminatedPlayersAreIgnored() {
        assertEquals(AttackVerdict.ALLOWED_SPECTATOR, check(player(0), red))
        assertEquals(AttackVerdict.ALLOWED_SPECTATOR, check(red, player(0)))
    }
}
