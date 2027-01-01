package com.jodmdia.numberfillin.engine

import java.time.DayOfWeek
import java.time.LocalDate

/** Names a puzzle. The name alone is enough to build it again. */
sealed interface PuzzleId {
    val size: Int
    val level: Level
    val key: String

    /** Seed for puzzles that are made on the device. */
    val seed: Long get() = SeededRandom.seedFor(key)

    /** Puzzle [number], counted from 1, of the pack for one size and level. */
    data class Pack(override val size: Int, override val level: Level, val number: Int) : PuzzleId {
        override val key: String get() = "$size-${level.code}-$number"
    }

    /** The puzzle of one calendar day. Size and level follow the day of the week. */
    data class Daily(val date: LocalDate) : PuzzleId {
        override val size: Int get() = plan(date.dayOfWeek).first
        override val level: Level get() = plan(date.dayOfWeek).second
        override val key: String get() = "D-$date"
    }

    companion object {
        private fun plan(day: DayOfWeek): Pair<Int, Level> = when (day) {
            DayOfWeek.MONDAY -> 9 to Level.EASY
            DayOfWeek.TUESDAY -> 11 to Level.EASY
            DayOfWeek.WEDNESDAY -> 11 to Level.MEDIUM
            DayOfWeek.THURSDAY -> 13 to Level.MEDIUM
            DayOfWeek.FRIDAY -> 11 to Level.HARD
            DayOfWeek.SATURDAY -> 13 to Level.HARD
            DayOfWeek.SUNDAY -> 15 to Level.MEDIUM
        }

        fun parse(key: String): PuzzleId? {
            if (key.startsWith("D-")) {
                return runCatching { Daily(LocalDate.parse(key.substring(2))) }.getOrNull()
            }
            val parts = key.split('-')
            if (parts.size != 3 || parts[1].length != 1) return null
            val size = parts[0].toIntOrNull()?.takeIf { it in PuzzleGenerator.SIZES } ?: return null
            val level = Level.of(parts[1][0]) ?: return null
            val number = parts[2].toIntOrNull()?.takeIf { it > 0 } ?: return null
            return Pack(size, level, number)
        }
    }
}
