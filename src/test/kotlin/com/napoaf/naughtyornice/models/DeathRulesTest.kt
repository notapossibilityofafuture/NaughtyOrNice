package com.napoaf.naughtyornice.models

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeathRulesTest {

    private val rules = DeathRules.DEFAULT

    // Rule 1: green loses a life from any death.
    @Test
    fun greenLosesLifeFromAnyDeath() {
        for (cause in listOf(LifeChangeCause.DEATH_PVP, LifeChangeCause.DEATH_MOB, LifeChangeCause.DEATH_ENVIRONMENT)) {
            assertTrue(rules.losesLife(LifeColor.GREEN, cause))
        }
    }

    // Rule 2: yellow and red lose a life only from PvP.
    @Test
    fun yellowAndRedLoseLifeOnlyFromPvp() {
        for (color in listOf(LifeColor.YELLOW, LifeColor.RED)) {
            assertTrue(rules.losesLife(color, LifeChangeCause.DEATH_PVP))
            assertFalse(rules.losesLife(color, LifeChangeCause.DEATH_MOB))
            assertFalse(rules.losesLife(color, LifeChangeCause.DEATH_ENVIRONMENT))
        }
    }

    @Test
    fun eliminatedPlayersNeverLoseLives() {
        assertFalse(rules.losesLife(LifeColor.ELIMINATED, LifeChangeCause.DEATH_PVP))
    }
}
