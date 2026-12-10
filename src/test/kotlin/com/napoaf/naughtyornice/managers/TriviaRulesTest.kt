package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.QuestionType
import com.napoaf.naughtyornice.models.TriviaKind
import com.napoaf.naughtyornice.models.TriviaQuestion
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TriviaRulesTest {

    private fun choice(correct: Int, choices: List<String> = listOf("A", "B", "C", "D")) =
        TriviaQuestion("q", TriviaKind.NIGHTLY, "easy", QuestionType.CHOICE, "text", choices, correct)

    private fun text(vararg accepted: String) =
        TriviaQuestion("t", TriviaKind.NIGHTLY, "easy", QuestionType.TEXT, "text", acceptedAnswers = accepted.toList())

    // ---- grading ----

    @Test
    fun choiceQuestionsAreAnsweredByNumber() {
        val q = choice(correct = 2) // C
        assertEquals(true, TriviaRules.grade(q, "3"))
        assertEquals(false, TriviaRules.grade(q, "1"))
        assertEquals(false, TriviaRules.grade(q, " 4 "))
    }

    @Test
    fun numbersOutsideTheChoicesDoNotUseUpTheAttempt() {
        val q = choice(correct = 0)
        assertNull(TriviaRules.grade(q, "0"))
        assertNull(TriviaRules.grade(q, "5"))
        assertNull(TriviaRules.grade(q, "-1"))
    }

    @Test
    fun choiceQuestionsAlsoAcceptTheChoiceText() {
        val q = choice(correct = 1) // B
        assertEquals(true, TriviaRules.grade(q, "b"))
        assertEquals(false, TriviaRules.grade(q, "C"))
        assertNull(TriviaRules.grade(q, "Z"))
    }

    // A number is always "the Nth choice", even when the choice texts are numbers.
    @Test
    fun numbersAlwaysMeanThePositionOfTheChoice() {
        val q = choice(correct = 2, choices = listOf("4", "6", "8", "10")) // right answer is "8", the 3rd
        assertEquals(true, TriviaRules.grade(q, "3"))
        assertEquals(false, TriviaRules.grade(q, "4")) // the 4th choice ("10"), not the text "4"
        assertNull(TriviaRules.grade(q, "8")) // there is no 8th choice
    }

    @Test
    fun emptyAnswersAreInvalid() {
        assertNull(TriviaRules.grade(choice(0), ""))
        assertNull(TriviaRules.grade(text("x"), "   "))
    }

    @Test
    fun textAnswersIgnoreCaseSpacesAndAccents() {
        val q = text("Rudolph", "Rudolf")
        assertEquals(true, TriviaRules.grade(q, "  RUDOLPH "))
        assertEquals(true, TriviaRules.grade(q, "rudolf"))
        assertEquals(true, TriviaRules.grade(q, "rudólph"))
        assertEquals(false, TriviaRules.grade(q, "Dasher"))
    }

    @Test
    fun normalizeCollapsesWhitespaceAndRemovesAccents() {
        assertEquals("santa claus", TriviaRules.normalize("  Santá   CLAUS "))
    }

    // ---- who is still pending ----

    @Test
    fun pendingAreThePresentPlayersWhoHaveNotAnswered() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID(); val c = UUID.randomUUID()
        val pending = TriviaRules.pending(listOf(a, b, c), mapOf(a to true), present = setOf(a, b))
        assertEquals(listOf(b), pending) // c left, a already answered
    }

    @Test
    fun nobodyIsPendingWhenEveryonePresentAnsweredOrLeft() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID()
        assertTrue(TriviaRules.pending(listOf(a, b), mapOf(a to false, b to true), setOf(a, b)).isEmpty())
        assertTrue(TriviaRules.pending(listOf(a, b), emptyMap(), emptySet()).isEmpty())
    }

    // ---- outcome and Evil Snowmen ----

    @Test
    fun outcomeSeparatesCorrectWrongAndUnanswered() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID(); val c = UUID.randomUUID()
        val outcome = TriviaRules.outcome(mapOf(a to true, b to false), listOf(c), timedOut = false)
        assertEquals(listOf(a), outcome.correct)
        assertEquals(listOf(b), outcome.incorrect)
        assertEquals(listOf(c), outcome.unanswered)
    }

    @Test
    fun playersWhoRunOutOfTimeCountAsWrong() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID()
        val outcome = TriviaRules.outcome(mapOf(a to false), listOf(b), timedOut = true)
        assertEquals(listOf(a, b), outcome.incorrect)
        assertTrue(outcome.unanswered.isEmpty())
    }

    @Test
    fun everybodyWrongMeansEvilSnowmen() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID()
        assertTrue(TriviaRules.outcome(mapOf(a to false, b to false), emptyList(), false).allIncorrect)
        assertTrue(TriviaRules.outcome(emptyMap(), listOf(a, b), timedOut = true).allIncorrect)
    }

    @Test
    fun oneCorrectAnswerOrNobodyMeansNoSnowmen() {
        val a = UUID.randomUUID(); val b = UUID.randomUUID()
        assertFalse(TriviaRules.outcome(mapOf(a to true, b to false), emptyList(), false).allIncorrect)
        assertFalse(TriviaRules.outcome(emptyMap(), emptyList(), false).allIncorrect)
    }
}
