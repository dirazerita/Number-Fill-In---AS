package com.jodmdia.numberfillin.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PatternTest {

    @Test
    fun `generated patterns follow every rule`() {
        for (size in PuzzleGenerator.SIZES) repeat(200) { i ->
            val pattern = PatternGenerator(size, SeededRandom(i.toLong())).generate(16 + i % 12)
            assertNull(pattern.firstProblem())
            for (cell in 0 until pattern.cellCount) {
                if (!pattern.isWhite(cell)) continue
                assertTrue("every cell is crossed", pattern.acrossAt[cell] >= 0 && pattern.downAt[cell] >= 0)
            }
        }
    }

    @Test
    fun `broken patterns are rejected`() {
        assertEquals("not rotationally symmetric", Pattern.parse("...", "...", "..#").firstProblem())
        assertEquals("not connected", Pattern.parse("...", "###", "...").firstProblem())
        assertEquals("too many two-digit slots", Pattern.parse("..", "..").firstProblem())
        val wide = Array(11) { "..........." }
        assertEquals("slot length out of range", Pattern.parse(*wide).firstProblem())
    }

    @Test
    fun `slots and crossings are found`() {
        val pattern = Pattern.parse("...", ".#.", "...")
        assertEquals(4, pattern.slots.size)
        val top = pattern.slotAt(0, Direction.ACROSS)!!
        assertEquals(listOf(0, 1, 2), top.cells.toList())
        assertEquals(pattern.slotAt(2, Direction.DOWN), pattern.crossing(top, 2))
        assertNull(pattern.crossing(top, 1))
    }
}
