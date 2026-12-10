package com.napoaf.naughtyornice.utils

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldMatcherTest {

    @Test
    fun exactNamesMatchIgnoringCase() {
        val matcher = WorldMatcher(listOf("world", "world_nether"))
        assertTrue(matcher.matches("world"))
        assertTrue(matcher.matches("WORLD_NETHER"))
        assertFalse(matcher.matches("world_the_end"))
    }

    @Test
    fun wildcardsMatchAnyText() {
        val matcher = WorldMatcher(listOf("event_*"))
        assertTrue(matcher.matches("event_"))
        assertTrue(matcher.matches("event_nether"))
        assertFalse(matcher.matches("my_event_world"))
    }

    @Test
    fun exclusionsWinOverInclusions() {
        val matcher = WorldMatcher(listOf("*", "!aerostudio_*"))
        assertTrue(matcher.matches("world"))
        assertFalse(matcher.matches("aerostudio_12"))
    }

    @Test
    fun dotsAndOtherRegexCharactersAreLiteral() {
        val matcher = WorldMatcher(listOf("my.world"))
        assertTrue(matcher.matches("my.world"))
        assertFalse(matcher.matches("myxworld"))
    }

    @Test
    fun emptyPatternListMatchesNothing() {
        assertFalse(WorldMatcher(emptyList()).matches("world"))
    }
}
