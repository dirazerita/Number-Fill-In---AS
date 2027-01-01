package com.jodmdia.numberfillin.engine

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class StreakTest {
    private val today = LocalDate.of(2027, 3, 31)

    private fun days(vararg ago: Int) = ago.map { today.minusDays(it.toLong()) }.toSet()

    @Test
    fun `empty history has no streak`() {
        assertEquals(0, Streak.current(emptySet(), today))
        assertEquals(0, Streak.best(emptySet()))
    }

    @Test
    fun `days in a row count`() = assertEquals(4, Streak.current(days(0, 1, 2, 3), today))

    @Test
    fun `an open today does not hurt`() = assertEquals(3, Streak.current(days(1, 2, 3), today))

    @Test
    fun `one missed day does not break the streak`() = assertEquals(4, Streak.current(days(0, 1, 3, 4), today))

    @Test
    fun `two missed days in a week break it`() = assertEquals(3, Streak.current(days(0, 1, 3, 5, 6), today))

    @Test
    fun `one missed day in each week is fine`() {
        val solved = (0..20).filter { it != 3 && it != 10 && it != 17 }.toIntArray()
        assertEquals(18, Streak.current(days(*solved), today))
    }

    @Test
    fun `two missed days in a row break it`() = assertEquals(0, Streak.current(days(3, 4, 5), today))

    @Test
    fun `best streak looks at the whole history`() {
        assertEquals(5, Streak.best(days(0, 1, 20, 21, 22, 23, 24)))
    }
}
