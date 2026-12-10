package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.EffectSpec
import com.napoaf.naughtyornice.models.QuestionType
import com.napoaf.naughtyornice.models.RewardMode
import com.napoaf.naughtyornice.models.RewardSpec
import com.napoaf.naughtyornice.models.TriviaKind
import com.napoaf.naughtyornice.models.TriviaQuestion

/** Parses the entries of trivia.yml. Pure, so it is unit tested. */
object TriviaContentParser {

    data class ParseResult(val questions: List<TriviaQuestion>, val warnings: List<String>)

    private val ID_PATTERN = Regex("[A-Za-z0-9_.-]+")

    fun parse(raw: List<Map<*, *>>): ParseResult {
        val questions = ArrayList<TriviaQuestion>()
        val warnings = ArrayList<String>()
        val seen = HashSet<String>()

        for ((position, entry) in raw.withIndex()) {
            val label = "question #${position + 1}"
            val id = entry["id"]?.toString()?.trim().orEmpty()
            val text = entry["question"]?.toString()?.trim().orEmpty()
            if (id.isEmpty() || text.isEmpty()) {
                warnings += "$label: 'id' and 'question' are required"
                continue
            }
            if (!ID_PATTERN.matches(id)) {
                warnings += "$label ($id): the id may only contain letters, digits, '_', '.' and '-'"
                continue
            }
            if (!seen.add(id)) {
                warnings += "$label ($id): duplicated id, skipped"
                continue
            }

            val rawKind = entry["kind"]?.toString()
            val kind = if (rawKind == null) TriviaKind.NIGHTLY else TriviaKind.parse(rawKind)
            if (kind == null) {
                warnings += "$label ($id): unknown kind '$rawKind' (use nightly or nice)"
                continue
            }
            val difficulty = entry["difficulty"]?.toString()?.trim()?.lowercase().orEmpty().ifEmpty { "easy" }
            val choices = (entry["choices"] as? List<*>)?.map { it.toString() } ?: emptyList()
            val rawType = entry["type"]?.toString()?.trim()?.lowercase()
            val type = when (rawType) {
                "choice" -> QuestionType.CHOICE
                "text" -> QuestionType.TEXT
                null -> if (choices.isNotEmpty()) QuestionType.CHOICE else QuestionType.TEXT
                else -> {
                    warnings += "$label ($id): unknown type '$rawType' (use choice or text)"
                    continue
                }
            }
            val answer = entry["answer"]

            when (type) {
                QuestionType.CHOICE -> {
                    if (choices.size < 2) {
                        warnings += "$label ($id): a choice question needs at least 2 choices"
                        continue
                    }
                    val index = when (answer) {
                        is Number -> answer.toInt() - 1
                        null -> -1
                        else -> choices.indexOfFirst { TriviaRules.normalize(it) == TriviaRules.normalize(answer.toString()) }
                    }
                    if (index !in choices.indices) {
                        warnings += "$label ($id): 'answer' must be the number of a choice (1-${choices.size}) or its text"
                        continue
                    }
                    questions += TriviaQuestion(id, kind, difficulty, type, text, choices, correctIndex = index)
                }
                QuestionType.TEXT -> {
                    val accepted = when (answer) {
                        is List<*> -> answer.map { it.toString().trim() }
                        null -> emptyList()
                        else -> listOf(answer.toString().trim())
                    }.filter { it.isNotEmpty() }
                    if (accepted.isEmpty()) {
                        warnings += "$label ($id): a text question needs an 'answer' (or a list of accepted answers)"
                        continue
                    }
                    questions += TriviaQuestion(id, kind, difficulty, type, text, acceptedAnswers = accepted)
                }
            }
        }
        return ParseResult(questions, warnings)
    }
}

/** Parses the entries of rewards.yml. Pure. */
object RewardParser {

    private val NAME = Regex("[A-Za-z0-9_]+")

    /** "IRON_INGOT:4" or "IRON_INGOT" (amount 1). The amount must be 1-64. */
    fun parseItem(raw: String): RewardSpec? {
        val parts = raw.trim().split(':')
        if (parts.size !in 1..2) return null
        val name = parts[0].trim()
        if (!NAME.matches(name)) return null
        val amount = if (parts.size == 2) parts[1].trim().toIntOrNull() ?: return null else 1
        if (amount !in 1..64) return null
        return RewardSpec(name.uppercase(), amount)
    }

    /** "poison:10:1" = effect name, seconds, amplifier (amplifier optional, default 0). */
    fun parseEffect(raw: String): EffectSpec? {
        val parts = raw.trim().split(':')
        if (parts.size !in 2..3) return null
        val name = parts[0].trim().lowercase()
        if (!NAME.matches(name)) return null
        val seconds = parts[1].trim().toIntOrNull() ?: return null
        val amplifier = if (parts.size == 3) parts[2].trim().toIntOrNull() ?: return null else 0
        if (seconds <= 0 || amplifier < 0) return null
        return EffectSpec(name, seconds, amplifier)
    }

    fun parseMode(raw: String?): RewardMode? = when (raw?.trim()?.lowercase()) {
        "all" -> RewardMode.ALL
        "random-one" -> RewardMode.RANDOM_ONE
        else -> null
    }
}

/** Evil Snowmen numbers and names. Pure. */
object EvilSnowmanRules {

    fun spawnCount(players: Int, perPlayer: Int, maxTotal: Int): Int =
        (players * perPlayer).coerceAtMost(maxTotal).coerceAtLeast(0)

    /** Some snowmen carry a name from [names] (a share of [namedFraction]); the rest are unnamed (null). */
    fun pickName(names: List<String>, namedFraction: Double, random: kotlin.random.Random): String? {
        val clean = names.filter { it.isNotBlank() }
        if (clean.isEmpty() || random.nextDouble() >= namedFraction) return null
        return clean.random(random)
    }
}
