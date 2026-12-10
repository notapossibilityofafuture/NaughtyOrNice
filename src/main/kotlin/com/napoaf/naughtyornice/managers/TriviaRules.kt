package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.QuestionType
import com.napoaf.naughtyornice.models.TriviaQuestion
import java.text.Normalizer
import java.util.UUID

/** Trivia grading and bookkeeping as pure functions (no Bukkit types, unit tested). */
object TriviaRules {

    data class Outcome(
        val correct: List<UUID>,
        val incorrect: List<UUID>,
        val unanswered: List<UUID>,
    ) {
        /** Everybody who took part answered wrongly (nobody got it right): the Evil Snowmen come. */
        val allIncorrect: Boolean get() = correct.isEmpty() && incorrect.isNotEmpty()
    }

    /** Lowercase, no accents, single spaces: so "  Rudolph " and "rudólph" match. */
    fun normalize(text: String): String =
        Normalizer.normalize(text.trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .lowercase()
            .replace(Regex("\\s+"), " ")

    /**
     * Grades an answer. Returns null when the input is not a valid answer (empty, or a number outside the
     * choices of a multiple-choice question), so the player keeps their single attempt.
     * Numbers always mean "the Nth choice"; any other text is compared with the choice texts.
     */
    fun grade(question: TriviaQuestion, input: String): Boolean? {
        val cleaned = input.trim()
        if (cleaned.isEmpty()) return null
        return when (question.type) {
            QuestionType.CHOICE -> {
                val number = cleaned.toIntOrNull()
                val index = if (number != null) {
                    number - 1
                } else {
                    question.choices.indexOfFirst { normalize(it) == normalize(cleaned) }
                }
                if (index !in question.choices.indices) null else index == question.correctIndex
            }
            QuestionType.TEXT -> question.acceptedAnswers.any { normalize(it) == normalize(cleaned) }
        }
    }

    /** Participants that are still around and have not answered. The question ends when this is empty. */
    fun pending(participants: Collection<UUID>, answers: Map<UUID, Boolean>, present: Set<UUID>): List<UUID> =
        participants.filter { it in present && it !in answers }

    /**
     * Result of a question. If it ended by [timedOut], players who did not answer count as wrong
     * (PENDING organizer confirmation); otherwise they are reported as unanswered.
     */
    fun outcome(answers: Map<UUID, Boolean>, unanswered: Collection<UUID>, timedOut: Boolean): Outcome {
        val correct = answers.filter { it.value }.keys.toList()
        val wrong = answers.filter { !it.value }.keys.toList()
        return if (timedOut) Outcome(correct, wrong + unanswered, emptyList()) else Outcome(correct, wrong, unanswered.toList())
    }
}
