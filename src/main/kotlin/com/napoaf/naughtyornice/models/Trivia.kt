package com.napoaf.naughtyornice.models

enum class TriviaKind {
    /** The question Santa Bot asks every night. */
    NIGHTLY,
    /** The one-time trivia whose winners vote for the Nice List. */
    NICE;

    companion object {
        fun parse(raw: String?): TriviaKind? = entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
    }
}

enum class QuestionType { CHOICE, TEXT }

/**
 * A trivia question. For CHOICE, [correctIndex] is the 0-based index of the right choice.
 * For TEXT, [acceptedAnswers] lists every accepted answer.
 */
data class TriviaQuestion(
    val id: String,
    val kind: TriviaKind,
    val difficulty: String,
    val type: QuestionType,
    val text: String,
    val choices: List<String> = emptyList(),
    val correctIndex: Int = -1,
    val acceptedAnswers: List<String> = emptyList(),
) {
    /** The answer shown to everybody when the question ends. */
    val displayAnswer: String
        get() = when (type) {
            QuestionType.CHOICE -> choices.getOrElse(correctIndex) { "?" }
            QuestionType.TEXT -> acceptedAnswers.firstOrNull() ?: "?"
        }
}

enum class AnswerResult {
    CORRECT,
    INCORRECT,
    NO_QUESTION,
    NOT_ALLOWED,
    ALREADY_ANSWERED,
    /** Not a valid answer to a multiple-choice question (the attempt is not used up). */
    INVALID_INPUT,
}

enum class TriviaStart { STARTED, ALREADY_OPEN, DISABLED, NO_QUESTION }
