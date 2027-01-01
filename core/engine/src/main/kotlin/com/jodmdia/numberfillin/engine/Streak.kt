package com.jodmdia.numberfillin.engine

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * A gentle streak. It counts daily puzzles solved on their own day. One missed day does not break it,
 * as long as the previous missed day is at least a week away.
 */
object Streak {
    private const val DAYS_BETWEEN_MISSES = 7L

    /** Solved days in the streak that is alive on [today]. An unsolved today does not count as missed yet. */
    fun current(solvedOnTime: Set<LocalDate>, today: LocalDate): Int =
        endingAt(solvedOnTime, if (today in solvedOnTime) today else today.minusDays(1))

    fun best(solvedOnTime: Set<LocalDate>): Int = solvedOnTime.maxOfOrNull { endingAt(solvedOnTime, it) } ?: 0

    private fun endingAt(solved: Set<LocalDate>, last: LocalDate): Int {
        val first = solved.minOrNull() ?: return 0
        var day = last
        var count = 0
        var miss: LocalDate? = null
        while (!day.isBefore(first)) {
            if (day in solved) {
                count++
            } else {
                val previous = miss
                if (previous != null && ChronoUnit.DAYS.between(day, previous) < DAYS_BETWEEN_MISSES) break
                miss = day
            }
            day = day.minusDays(1)
        }
        return count
    }
}
