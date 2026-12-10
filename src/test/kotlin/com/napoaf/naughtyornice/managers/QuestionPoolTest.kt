package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.QuestionType
import com.napoaf.naughtyornice.models.TriviaKind
import com.napoaf.naughtyornice.models.TriviaQuestion
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuestionPoolTest {

    private fun q(id: String, kind: TriviaKind = TriviaKind.NIGHTLY, difficulty: String = "easy") =
        TriviaQuestion(id, kind, difficulty, QuestionType.CHOICE, "text", listOf("A", "B"), 0)

    @Test
    fun picksOnlyTheRequestedKindAndDifficulty() {
        val pool = listOf(q("e1"), q("m1", difficulty = "medium"), q("n1", kind = TriviaKind.NICE))
        for (seed in 0 until 20) {
            val pick = assertNotNull(QuestionPool.pick(pool, TriviaKind.NIGHTLY, "medium", emptyList(), Random(seed)))
            assertEquals("m1", pick.question.id)
            assertFalse(pick.difficultyFallback)
        }
    }

    // A different question every night.
    @Test
    fun usedQuestionsAreNotRepeatedWhileOthersRemain() {
        val pool = listOf(q("a"), q("b"), q("c"))
        for (seed in 0 until 30) {
            val pick = assertNotNull(QuestionPool.pick(pool, TriviaKind.NIGHTLY, "easy", listOf("a", "b"), Random(seed)))
            assertEquals("c", pick.question.id)
            assertFalse(pick.recycled)
        }
    }

    @Test
    fun theWholePoolIsRecycledOnlyWhenEverythingWasUsed() {
        val pool = listOf(q("a"), q("b"), q("c"))
        val pick = assertNotNull(QuestionPool.pick(pool, TriviaKind.NIGHTLY, "easy", listOf("a", "b", "c"), Random(1)))
        assertTrue(pick.recycled)
    }

    @Test
    fun aRecycledPoolDoesNotRepeatLastNightsQuestion() {
        val pool = listOf(q("a"), q("b"), q("c"))
        for (seed in 0 until 40) {
            val pick = assertNotNull(QuestionPool.pick(pool, TriviaKind.NIGHTLY, "easy", listOf("a", "b", "c"), Random(seed)))
            assertTrue(pick.question.id != "c", "repeated the last question")
        }
    }

    @Test
    fun aSingleQuestionPoolCanRepeat() {
        val pick = assertNotNull(QuestionPool.pick(listOf(q("only")), TriviaKind.NIGHTLY, "easy", listOf("only")))
        assertEquals("only", pick.question.id)
        assertTrue(pick.recycled)
    }

    @Test
    fun anyDifficultyIsUsedWhenTheWantedOneHasNoQuestions() {
        val pick = assertNotNull(QuestionPool.pick(listOf(q("e1")), TriviaKind.NIGHTLY, "hard", emptyList()))
        assertEquals("e1", pick.question.id)
        assertTrue(pick.difficultyFallback)
    }

    @Test
    fun noQuestionsOfTheKindMeansNoPick() {
        assertNull(QuestionPool.pick(listOf(q("n1", kind = TriviaKind.NICE)), TriviaKind.NIGHTLY, "easy", emptyList()))
        assertNull(QuestionPool.pick(emptyList(), TriviaKind.NIGHTLY, "easy", emptyList()))
    }
}
