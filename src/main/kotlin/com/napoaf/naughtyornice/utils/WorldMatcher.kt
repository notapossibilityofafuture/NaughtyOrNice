package com.napoaf.naughtyornice.utils

/**
 * Matches world names against patterns. `*` matches any text, case is ignored, and a pattern starting
 * with `!` excludes (exclusions win). Example: [`aero_*`, `world_nether`, `!aerostudio_*`].
 */
class WorldMatcher(patterns: Collection<String>) {

    private val include = patterns.filter { !it.startsWith("!") }.map { compile(it) }
    private val exclude = patterns.filter { it.startsWith("!") }.map { compile(it.drop(1)) }

    fun matches(name: String): Boolean = exclude.none { it.matches(name) } && include.any { it.matches(name) }

    private fun compile(pattern: String): Regex =
        Regex(pattern.trim().split('*').joinToString(".*") { Regex.escape(it) }, RegexOption.IGNORE_CASE)
}
