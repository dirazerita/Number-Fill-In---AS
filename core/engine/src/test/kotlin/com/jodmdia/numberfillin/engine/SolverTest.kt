package com.jodmdia.numberfillin.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolverTest {

    /** Counts solutions without any shortcut, to check the real solver against something independent. */
    private fun bruteForce(puzzle: Puzzle): Int {
        val pattern = puzzle.pattern
        val grid = Solver.printedDigits(puzzle)
        val free = puzzle.numbers.byLength.map { it.toMutableList() }
        fun place(index: Int): Int {
            if (index == pattern.slots.size) return 1
            val slot = pattern.slots[index]
            var count = 0
            for (number in free[slot.length].toList()) {
                val before = slot.cells.map { grid[it] }
                val fits = slot.cells.indices.all { before[it] < 0 || before[it] == NumberList.digitOf(number, slot.length, it) }
                if (!fits) continue
                slot.cells.forEachIndexed { p, cell -> grid[cell] = NumberList.digitOf(number, slot.length, p) }
                free[slot.length].remove(number)
                count += place(index + 1)
                free[slot.length].add(number)
                slot.cells.forEachIndexed { p, cell -> grid[cell] = before[p] }
            }
            return count
        }
        return place(0)
    }

    private fun puzzle(vararg rows: String): Puzzle {
        val n = rows.size
        return Puzzle(
            Pattern.parse(*rows),
            IntArray(n * n) { rows[it / n][it % n].let { c -> if (c == '#') -1 else c - '0' } },
            IntArray(0),
        )
    }

    @Test
    fun `solver agrees with brute force on small grids`() {
        var unique = 0
        var several = 0
        for (seed in 0L until 400L) {
            val random = SeededRandom(seed)
            // An all-white square mirrors over its diagonal, so it always has at least two solutions.
            val pattern = if (seed % 3 == 0L) {
                Pattern(4, BooleanArray(16) { true })
            } else {
                PatternGenerator(5, random).generate(16)
            }
            val digits = IntArray(pattern.cellCount) { if (pattern.isWhite(it)) 1 + random.nextInt(2 + (seed % 4).toInt()) else -1 }
            val puzzle = Puzzle(pattern, digits, IntArray(0))
            if (puzzle.firstFillProblem() != null) continue
            val expected = bruteForce(puzzle)
            val found = Solver(pattern, puzzle.numbers).solve(Solver.printedDigits(puzzle), limit = Int.MAX_VALUE)
            assertEquals("seed $seed", expected, found.solutions.size)
            assertEquals("seed $seed", expected == 1, Solver.hasExactlyOneSolution(puzzle))
            if (expected == 1) unique++ else several++
        }
        println("RESULT solver against brute force: $unique grids with one solution, $several with more")
        assertTrue(unique > 20 && several > 20)
    }

    @Test
    fun `a grid that mirrors over its diagonal has two solutions`() {
        val square = puzzle("123", "456", "789")
        assertTrue(square.pattern.isMirrorSymmetric())
        assertFalse(Solver.hasExactlyOneSolution(square))
        val withStarter = square.withStarters(intArrayOf(0))
        assertTrue(Solver.hasExactlyOneSolution(withStarter))
    }

    @Test
    fun `contradicting digits give no solution`() {
        val p = Tutorial.puzzle
        val known = Solver.printedDigits(p)
        known[1] = (p.solution[1] + 1) % 10
        assertEquals(0, Solver(p.pattern, p.numbers).solve(known).solutions.size)
    }

    @Test
    fun `human steps only ever place correct numbers`() {
        for (level in Level.entries) for (seed in 1L..15L) {
            val puzzle = PuzzleGenerator.generate(if (seed % 2 == 0L) 9 else 13, level, seed)
            val logic = LogicSolver(puzzle)
            val known = Solver.printedDigits(puzzle)
            var steps = 0
            while (known.indices.any { puzzle.pattern.isWhite(it) && known[it] < 0 }) {
                val step = logic.nextStep(known)
                assertNotNull("$level $seed after $steps steps", step)
                assertEquals("$level $seed ${step!!.technique}", puzzle.numberInSlot[step.slot], step.number)
                val slot = puzzle.pattern.slots[step.slot]
                slot.cells.forEachIndexed { p, cell -> known[cell] = NumberList.digitOf(step.number, slot.length, p) }
                steps++
            }
        }
    }

    @Test
    fun `tutorial puzzle has one solution and needs only easy steps`() {
        val puzzle = Tutorial.puzzle
        assertTrue(Solver.hasExactlyOneSolution(puzzle))
        assertEquals(Level.EASY, PuzzleGenerator.levelOf(LogicSolver(puzzle).grade()))
    }
}
