package com.jodmdia.numberfillin.engine

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GeneratorTest {

    @Test
    fun `1000 puzzles from random seeds have exactly one solution`() {
        val base = System.nanoTime()
        println("RESULT random generator test uses base seed $base")
        val levels = Level.entries
        repeat(1_000) { i ->
            val size = PuzzleGenerator.SIZES[i % PuzzleGenerator.SIZES.size]
            val level = levels[i / PuzzleGenerator.SIZES.size % levels.size]
            val puzzle = PuzzleGenerator.generate(size, level, base + i)
            val name = "$size $level seed ${base + i}"
            assertTrue(name, Solver.hasExactlyOneSolution(puzzle))
            assertNull(name, puzzle.pattern.firstProblem())
            assertNull(name, puzzle.firstFillProblem())
        }
    }

    @Test
    fun `the same seed gives the same puzzle`() {
        for (size in PuzzleGenerator.SIZES) {
            val a = PuzzleGenerator.generate(size, Level.MEDIUM, 42)
            val b = PuzzleGenerator.generate(size, Level.MEDIUM, 42)
            assertArrayEquals(a.solution, b.solution)
            assertArrayEquals(a.starters, b.starters)
        }
    }

    /** If this fails, players with different app versions would get different daily puzzles. */
    @Test
    fun `daily puzzles never change`() {
        val monday = LocalDate.of(2027, 1, 4)
        val hashes = (0L..6L).map { day ->
            val id = PuzzleId.Daily(monday.plusDays(day))
            PuzzleGenerator.generate(id.size, id.level, id.seed).solution.contentHashCode()
        }
        assertEquals(DAILY_HASHES, hashes)
    }

    @Test
    fun `a 13x13 medium puzzle is made quickly`() {
        PuzzleGenerator.generate(13, Level.MEDIUM, 1) // warm up
        val times = (1L..200L).map { seed ->
            val start = System.nanoTime()
            PuzzleGenerator.generate(13, Level.MEDIUM, seed * 31)
            (System.nanoTime() - start) / 1_000_000.0
        }.sorted()
        println("RESULT 13x13 medium on this JVM: median %.2f ms, slowest %.2f ms".format(times[100], times.last()))
        assertTrue(times.last() < 500)
    }

    @Test
    fun `digits are used about equally often`() {
        val counts = IntArray(10)
        repeat(50) { i -> PuzzleGenerator.generate(13, Level.MEDIUM, i.toLong()).solution.forEach { if (it >= 0) counts[it]++ } }
        val average = counts.sum() / 10.0
        for (digit in 0..9) assertTrue("digit $digit: ${counts[digit]} of $average", counts[digit] > average * 0.7 && counts[digit] < average * 1.3)
    }

    @Test
    fun `packs survive writing and reading`() {
        val key = PuzzlePack.Key(17, Level.EASY)
        val puzzles = List(5) { PuzzleGenerator.generate(17, Level.EASY, it.toLong()) }
        val archive = PuzzlePack.read(PuzzlePack.write(mapOf(key to puzzles)))
        assertEquals(5, archive.count(17, Level.EASY))
        puzzles.forEachIndexed { i, puzzle ->
            val copy = archive.puzzle(17, Level.EASY, i + 1)!!
            assertArrayEquals(puzzle.solution, copy.solution)
            assertArrayEquals(puzzle.starters, copy.starters)
        }
        assertNull(archive.puzzle(17, Level.EASY, 6))
    }

    @Test
    fun `puzzle ids can be read back`() {
        val ids = listOf(PuzzleId.Pack(13, Level.EXPERT, 241), PuzzleId.Daily(LocalDate.of(2027, 2, 28)))
        ids.forEach { assertEquals(it, PuzzleId.parse(it.key)) }
        listOf("", "13-Q-1", "14-E-1", "13-E-0", "13-E", "D-2027-02-30").forEach { assertNull(it, PuzzleId.parse(it)) }
    }

    private companion object {
        val DAILY_HASHES = listOf(1075704940, 958866849, 1079183389, 1111469335, -1694621071, -1432880787, 72768020)
    }
}
