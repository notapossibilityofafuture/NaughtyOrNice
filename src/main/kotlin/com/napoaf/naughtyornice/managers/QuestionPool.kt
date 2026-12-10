package com.napoaf.naughtyornice.managers

import com.napoaf.naughtyornice.models.TriviaKind
import com.napoaf.naughtyornice.models.TriviaQuestion
import kotlin.random.Random

/** Picks tonight's question: a different one every night, of the session's difficulty. Pure. */
object QuestionPool {

    data class Pick(
        val question: TriviaQuestion,
        /** Every question of this kind was already used, so the pool started over. */
        val recycled: Boolean,
        /** No question had the wanted difficulty, so any difficulty was used. */
        val difficultyFallback: Boolean,
    )

    /** [usedIds] is in the order the questions were asked (oldest first). */
    fun pick(
        pool: List<TriviaQuestion>,
        kind: TriviaKind,
        difficulty: String,
        usedIds: List<String>,
        random: Random = Random.Default,
    ): Pick? {
        val ofKind = pool.filter { it.kind == kind }
        if (ofKind.isEmpty()) return null
        val matching = ofKind.filter { it.difficulty.equals(difficulty, ignoreCase = true) }
        val fallback = matching.isEmpty()
        val candidates = if (fallback) ofKind else matching

        val fresh = candidates.filter { it.id !in usedIds }
        if (fresh.isNotEmpty()) return Pick(fresh.random(random), recycled = false, difficultyFallback = fallback)

        // Everything was used: start over, but never repeat the question asked last night if there is a choice.
        val last = usedIds.lastOrNull()
        val again = candidates.filter { it.id != last }.ifEmpty { candidates }
        return Pick(again.random(random), recycled = true, difficultyFallback = fallback)
    }
}
