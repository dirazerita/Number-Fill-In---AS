package com.jodmdia.numberfillin.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Checks every puzzle in the file that ships inside the app. */
class ShippedPuzzlesTest {
    private val archive = PuzzlePack.read(File(System.getProperty("puzzle.pack")).readBytes())

    private fun forEachPuzzle(action: (PuzzlePack.Key, Int, Puzzle) -> Unit): Int {
        var total = 0
        for (key in archive.keys) for (number in 1..archive.count(key.size, key.level)) {
            action(key, number, archive.puzzle(key.size, key.level, number)!!)
            total++
        }
        return total
    }

    @Test
    fun `every shipped puzzle has exactly one solution`() {
        val failures = ArrayList<String>()
        val total = forEachPuzzle { key, number, puzzle ->
            if (!Solver.hasExactlyOneSolution(puzzle)) failures += "$key $number"
        }
        println("RESULT shipped puzzles checked: $total, without exactly one solution: ${failures.size}")
        assertEquals(emptyList<String>(), failures)
        assertTrue("at least 4,000 puzzles ship", total >= 4_000)
    }

    @Test
    fun `every shipped puzzle follows the pattern and fill rules`() {
        forEachPuzzle { key, number, puzzle ->
            assertNull("$key $number", puzzle.pattern.firstProblem())
            assertNull("$key $number", puzzle.firstFillProblem())
            assertEquals(key.size, puzzle.size)
        }
    }

    @Test
    fun `every shipped puzzle has the level it is sold as and easy never needs look-ahead`() {
        forEachPuzzle { key, number, puzzle ->
            val grade = LogicSolver(puzzle).grade()
            assertTrue("$key $number", grade.solved)
            assertEquals("$key $number", key.level, PuzzleGenerator.levelOf(grade))
            if (key.level == Level.EASY) {
                assertEquals("$key $number", 0, grade.lookAheads)
                assertEquals("$key $number", 0, grade.comparisons)
            }
        }
    }

    @Test
    fun `no puzzle ships twice and all sizes and levels are there`() {
        val seen = HashSet<List<Int>>()
        forEachPuzzle { key, number, puzzle -> assertTrue("$key $number", seen.add(puzzle.solution.toList())) }
        for (size in PuzzleGenerator.SIZES) for (level in Level.entries) assertTrue(archive.count(size, level) >= 200)
    }
}
