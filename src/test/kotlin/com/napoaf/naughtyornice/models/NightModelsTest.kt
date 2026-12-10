package com.napoaf.naughtyornice.models

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NightModelsTest {

    @Test
    fun nightPhaseParsesStoredNames() {
        for (phase in NightPhase.entries) assertEquals(phase, NightPhase.parse(phase.name))
        assertEquals(NightPhase.TRIVIA, NightPhase.parse(" trivia "))
        assertNull(NightPhase.parse("dawn"))
        assertNull(NightPhase.parse(null))
    }

    @Test
    fun afterTriviaParsesConfigValues() {
        assertEquals(AfterTrivia.SKIP_TO_SUNRISE, AfterTrivia.parse("skip-to-sunrise"))
        assertEquals(AfterTrivia.RELEASE, AfterTrivia.parse("RELEASE"))
        assertNull(AfterTrivia.parse("later"))
        assertNull(AfterTrivia.parse(null))
    }
}
