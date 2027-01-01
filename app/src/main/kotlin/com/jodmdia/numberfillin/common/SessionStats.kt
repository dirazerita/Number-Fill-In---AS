package com.jodmdia.numberfillin.common

import com.jodmdia.numberfillin.data.GameRepository
import javax.inject.Inject
import javax.inject.Singleton

/** Counts solved puzzles since the app came to the front. */
@Singleton
class SessionStats @Inject constructor(private val games: GameRepository) {
    private var count = 0

    /** Notes one solved puzzle. Returns true when it is the first one ever on this device. */
    suspend fun solved(): Boolean {
        count++
        // The solve itself may or may not be stored yet, so one row still means "the first".
        return count == 1 && games.solveCount() <= 1
    }

    /** Hands out the count and starts again. */
    fun takeCount(): Int = count.also { count = 0 }
}
