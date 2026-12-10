package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.EffectSpec
import com.napoaf.naughtyornice.models.QuestionType
import com.napoaf.naughtyornice.models.RewardMode
import com.napoaf.naughtyornice.models.RewardSpec
import com.napoaf.naughtyornice.models.TriviaKind
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContentParsersTest {

    private fun parse(vararg entries: Map<String, Any?>) = TriviaContentParser.parse(entries.toList())

    // ---- trivia.yml ----

    @Test
    fun aChoiceQuestionUsesDefaultsAndANumericAnswer() {
        val result = parse(mapOf("id" to "q1", "question" to "Which?", "choices" to listOf("a", "b", "c"), "answer" to 2))
        assertTrue(result.warnings.isEmpty())
        val q = result.questions.single()
        assertEquals(TriviaKind.NIGHTLY, q.kind)
        assertEquals("easy", q.difficulty)
        assertEquals(QuestionType.CHOICE, q.type)
        assertEquals(1, q.correctIndex)
        assertEquals("b", q.displayAnswer)
    }

    @Test
    fun aChoiceAnswerCanBeGivenAsText() {
        val q = parse(mapOf("id" to "q", "question" to "?", "choices" to listOf("Cat", "Dog"), "answer" to "dog")).questions.single()
        assertEquals(1, q.correctIndex)
    }

    @Test
    fun aTextQuestionAcceptsAListOfAnswers() {
        val q = parse(mapOf("id" to "t", "question" to "?", "type" to "text", "answer" to listOf("Rudolph", "Rudolf"))).questions.single()
        assertEquals(QuestionType.TEXT, q.type)
        assertEquals(listOf("Rudolph", "Rudolf"), q.acceptedAnswers)
    }

    @Test
    fun theKindAndDifficultyAreRead() {
        val q = parse(
            mapOf("id" to "n", "kind" to "nice", "difficulty" to "HARD", "question" to "?", "choices" to listOf("a", "b"), "answer" to 1)
        ).questions.single()
        assertEquals(TriviaKind.NICE, q.kind)
        assertEquals("hard", q.difficulty)
    }

    @Test
    fun badQuestionsAreSkippedWithAWarning() {
        val result = parse(
            mapOf("id" to "no-text"),
            mapOf("id" to "bad id!", "question" to "?", "choices" to listOf("a", "b"), "answer" to 1),
            mapOf("id" to "range", "question" to "?", "choices" to listOf("a", "b"), "answer" to 3),
            mapOf("id" to "one", "question" to "?", "choices" to listOf("a"), "answer" to 1),
            mapOf("id" to "kind", "kind" to "weekly", "question" to "?", "choices" to listOf("a", "b"), "answer" to 1),
            mapOf("id" to "type", "type" to "essay", "question" to "?", "answer" to "x"),
            mapOf("id" to "empty-text", "type" to "text", "question" to "?"),
            mapOf("id" to "ok", "question" to "?", "choices" to listOf("a", "b"), "answer" to 1),
        )
        assertEquals(listOf("ok"), result.questions.map { it.id })
        assertEquals(7, result.warnings.size)
    }

    @Test
    fun duplicatedIdsKeepTheFirstQuestion() {
        val result = parse(
            mapOf("id" to "dup", "question" to "first", "choices" to listOf("a", "b"), "answer" to 1),
            mapOf("id" to "dup", "question" to "second", "choices" to listOf("a", "b"), "answer" to 2),
        )
        assertEquals(listOf("first"), result.questions.map { it.text })
        assertEquals(1, result.warnings.size)
    }

    // ---- rewards.yml ----

    @Test
    fun rewardItemsHaveAnOptionalAmount() {
        assertEquals(RewardSpec("IRON_INGOT", 4), RewardParser.parseItem("iron_ingot:4"))
        assertEquals(RewardSpec("BREAD", 1), RewardParser.parseItem(" BREAD "))
        assertEquals(RewardSpec("ARROW", 64), RewardParser.parseItem("ARROW:64"))
    }

    @Test
    fun invalidRewardItemsAreRejected() {
        assertNull(RewardParser.parseItem(""))
        assertNull(RewardParser.parseItem("BREAD:0"))
        assertNull(RewardParser.parseItem("BREAD:65"))
        assertNull(RewardParser.parseItem("BREAD:many"))
        assertNull(RewardParser.parseItem("BREAD:1:2"))
        assertNull(RewardParser.parseItem("bad name"))
    }

    @Test
    fun penaltyEffectsAreNameSecondsAndAmplifier() {
        assertEquals(EffectSpec("poison", 10, 1), RewardParser.parseEffect("Poison:10:1"))
        assertEquals(EffectSpec("slowness", 5, 0), RewardParser.parseEffect("slowness:5"))
        assertNull(RewardParser.parseEffect("poison"))
        assertNull(RewardParser.parseEffect("poison:0"))
        assertNull(RewardParser.parseEffect("poison:10:-1"))
        assertNull(RewardParser.parseEffect("poison:x"))
    }

    @Test
    fun rewardModesParse() {
        assertEquals(RewardMode.ALL, RewardParser.parseMode("ALL"))
        assertEquals(RewardMode.RANDOM_ONE, RewardParser.parseMode(" random-one "))
        assertNull(RewardParser.parseMode("some"))
        assertNull(RewardParser.parseMode(null))
    }

    // ---- Evil Snowmen ----

    @Test
    fun snowmenCountIsPerPlayerWithATotalCap() {
        assertEquals(6, EvilSnowmanRules.spawnCount(players = 3, perPlayer = 2, maxTotal = 24))
        assertEquals(24, EvilSnowmanRules.spawnCount(players = 20, perPlayer = 2, maxTotal = 24))
        assertEquals(0, EvilSnowmanRules.spawnCount(players = 0, perPlayer = 2, maxTotal = 24))
        assertEquals(0, EvilSnowmanRules.spawnCount(players = 5, perPlayer = 0, maxTotal = 24))
    }

    @Test
    fun snowmenNamesComeFromTheListOrAreOmitted() {
        assertNull(EvilSnowmanRules.pickName(emptyList(), 1.0, Random(1)))
        assertNull(EvilSnowmanRules.pickName(listOf("Frosty"), 0.0, Random(1)))
        assertEquals("Frosty", EvilSnowmanRules.pickName(listOf("Frosty", " "), 1.0, Random(1)))
    }
}
