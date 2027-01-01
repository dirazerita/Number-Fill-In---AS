package com.jodmdia.numberfillin.review

/** Decides when the Play review card may be asked for. It never asks for a rating itself and filters nobody. */
object ReviewPolicy {
    const val MIN_SOLVED = 3
    const val MIN_BETWEEN_PROMPTS = 90L * 24 * 60 * 60 * 1_000

    fun mayAsk(solved: Int, lastPromptAt: Long?, now: Long, adJustShown: Boolean, errorJustShown: Boolean): Boolean =
        solved >= MIN_SOLVED &&
            !adJustShown &&
            !errorJustShown &&
            // A clock that was set back counts as too soon.
            (lastPromptAt == null || now - lastPromptAt >= MIN_BETWEEN_PROMPTS)
}
