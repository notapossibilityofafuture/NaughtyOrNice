package com.napoaf.naughtyornice.models

/** Contents of trivia.yml. */
data class TriviaContent(
    val questions: List<TriviaQuestion>,
    val difficulties: Map<Int, String>,
) {
    fun difficultyFor(session: Int): String = difficulties[session] ?: "easy"
}

data class RewardSpec(val material: String, val amount: Int)

data class EffectSpec(val effect: String, val seconds: Int, val amplifier: Int)

enum class RewardMode { ALL, RANDOM_ONE }

/**
 * What a session gives: [items] for a correct answer (all of them or one at random), [coalOnIncorrect] pieces of
 * coal for a wrong answer, and an optional penalty for wrong answers (damage in health points and effects).
 * The penalty is PENDING organizer confirmation, so it is empty by default.
 */
data class RewardProfile(
    val mode: RewardMode,
    val items: List<RewardSpec>,
    val coalOnIncorrect: Int,
    val penaltyDamage: Double,
    val penaltyEffects: List<EffectSpec>,
)

/** Contents of rewards.yml. */
data class RewardsContent(
    val sessions: Map<Int, RewardProfile>,
    val nice: RewardProfile,
) {
    fun forSession(session: Int): RewardProfile = sessions[session] ?: RewardProfile(RewardMode.ALL, emptyList(), 1, 0.0, emptyList())
}
