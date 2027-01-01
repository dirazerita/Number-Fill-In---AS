package com.jodmdia.numberfillin.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaySessionTest {
    private val puzzle = PuzzleGenerator.generate(9, Level.MEDIUM, 5)
    private val slots = puzzle.pattern.slots

    private fun PlaySession.place(slot: Int, number: Int = puzzle.numberInSlot[slot], pencil: Boolean = false): PlaySession =
        play(board.place(slots[slot], number, pencil)!!)

    private fun solved(session: PlaySession = PlaySession.start(puzzle)): PlaySession =
        slots.fold(session) { s, slot -> s.board.place(slot, puzzle.numberInSlot[slot.index], false)?.let(s::play) ?: s }

    @Test
    fun `placing every number solves the puzzle`() {
        val start = PlaySession.start(puzzle)
        assertFalse(start.board.isSolved)
        val end = solved()
        assertTrue(end.board.isSolved)
        assertEquals(slots.size, end.board.usedCount)
        assertTrue(end.board.wrongCells().isEmpty())
    }

    @Test
    fun `undo and redo go all the way back and forth`() {
        var session = solved()
        val end = session.board.entries
        val steps = session.cursor
        repeat(steps) { session = session.undo() }
        assertEquals(Entries.start(puzzle), session.board.entries)
        assertFalse(session.canUndo)
        repeat(steps) { session = session.redo() }
        assertEquals(end, session.board.entries)
        assertFalse(session.canRedo)
    }

    @Test
    fun `a new move after undo drops the undone moves`() {
        val session = PlaySession.start(puzzle).place(0).undo().place(1)
        assertFalse(session.canRedo)
        assertEquals(1, session.cursor)
    }

    @Test
    fun `a session can be stored and restored`() {
        var session = PlaySession.start(puzzle)
        val moves = ArrayList<Move>()
        for (slot in slots.take(6)) {
            val move = session.board.place(slot, puzzle.numberInSlot[slot.index], slot.index % 2 == 0) ?: continue
            moves += move
            session = session.play(move)
        }
        val stored = moves.map { Move.decode(it.encode())!! }
        val restored = PlaySession.restore(puzzle, stored, moves.size)!!
        assertEquals(session.board.entries, restored.board.entries)
        assertEquals(session.undo().board.entries, restored.undo().board.entries)
        assertEquals(session.board.entries, Entries.decode(session.board.entries.encode(), 81))
        assertNull(PlaySession.restore(puzzle, stored, moves.size + 1))
        assertNull(PlaySession.restore(puzzle, listOf(Move(listOf(CellChange(9_999, 0, 1)))), 1))
        assertNull(Move.decode("nonsense"))
    }

    /** A rival app marks a two-digit number as used when it only stands inside a longer number. */
    @Test
    fun `only complete slots use up a number`() {
        for (seed in 1L..40L) {
            val p = PuzzleGenerator.generate(11, Level.MEDIUM, seed)
            var session = PlaySession.start(p)
            for (slot in p.pattern.slots.filter { it.length > 2 && it.direction == Direction.ACROSS }) {
                session = session.board.place(slot, p.numberInSlot[slot.index], false)?.let(session::play) ?: session
            }
            val board = session.board
            for (number in p.numbers.byLength[2]) {
                val shown = p.pattern.slots.any { it.length == 2 && board.reading[it.index] == number }
                assertEquals(shown, board.isUsed(number))
            }
        }
    }

    @Test
    fun `the same number in two slots is a conflict`() {
        val (a, b) = slots.filter { it.direction == Direction.ACROSS }.groupBy { it.length }.values.first { it.size >= 2 }
        val number = puzzle.numberInSlot[a.index]
        var session = PlaySession.start(puzzle)
        for (slot in listOf(a, b)) slot.cells.forEachIndexed { p, cell ->
            session.board.type(cell, NumberList.digitOf(number, slot.length, p), false)?.let { session = session.play(it) }
        }
        assertEquals(SlotState.TWICE, session.board.slotStates[a.index])
        assertEquals(SlotState.TWICE, session.board.slotStates[b.index])
        assertTrue(session.board.conflictCells.containsAll(a.cells.toList()))
        assertFalse(session.board.isSolved)
    }

    @Test
    fun `placing a used number moves it`() {
        val (a, b) = slots.filter { it.direction == Direction.ACROSS }.groupBy { it.length }.values.first { it.size >= 2 }
        val number = puzzle.numberInSlot[a.index]
        val session = PlaySession.start(puzzle).place(a.index, number).place(b.index, number)
        assertEquals(b.index, session.board.slotOf(number))
        assertEquals(SlotState.EMPTY, session.board.slotStates[a.index])
    }

    @Test
    fun `erasing keeps digits of crossing numbers`() {
        val across = slots.first { it.direction == Direction.ACROSS }
        val down = puzzle.pattern.crossing(across, across.cells[0])!!
        val session = PlaySession.start(puzzle).place(across.index).place(down.index)
        val erased = session.play(session.board.eraseSlot(across)!!)
        assertEquals(puzzle.solution[across.cells[0]], erased.board.entries.digit(across.cells[0]))
        assertEquals(-1, erased.board.entries.digit(across.cells[1]))
        assertEquals(SlotState.GOOD, erased.board.slotStates[down.index])
    }

    @Test
    fun `printed digits never change`() {
        val p = Tutorial.puzzle
        val board = PlaySession.start(p).board
        val printed = p.pattern.slots[p.starters[0]]
        assertNull(board.type(printed.cells[0], 1, false))
        assertNull(board.eraseCell(printed.cells[0]))
        assertNull(board.eraseSlot(printed))
        assertNull(board.place(printed, p.numbers.byLength[5].first { it != p.numberInSlot[printed.index] }, false))
        assertTrue(board.isUsed(p.numberInSlot[printed.index]))
    }

    @Test
    fun `pencil marks stay apart from ink`() {
        val session = PlaySession.start(puzzle).place(0, pencil = true)
        val number = puzzle.numberInSlot[0]
        assertTrue(session.board.isPencilled(number))
        assertTrue(session.board.hasPencil)
        val inked = session.play(session.board.finishPencil(keep = true)!!)
        assertFalse(inked.board.isPencilled(number))
        assertTrue(inked.board.isUsed(number))
        val removed = session.play(session.board.finishPencil(keep = false)!!)
        assertEquals(Entries.start(puzzle), removed.board.entries)
    }

    @Test
    fun `matching numbers and slots always include the right answer`() {
        var session = PlaySession.start(puzzle)
        for (slot in slots) {
            val number = puzzle.numberInSlot[slot.index]
            assertTrue(number in session.board.numbersFor(slot))
            assertTrue(slot in session.board.slotsFor(number))
            session = session.board.place(slot, number, false)?.let(session::play) ?: session
        }
    }

    @Test
    fun `hints lead to the solution and never lie`() {
        for (level in Level.entries) {
            val p = PuzzleGenerator.generate(11, level, 77)
            var session = PlaySession.start(p)
            var count = 0
            while (true) {
                val hint = HintFinder.find(session.board) ?: break
                hint as Hint.Next
                val slot = p.pattern.slots[hint.slot]
                assertEquals(p.numberInSlot[hint.slot], hint.number)
                val fitting = session.board.numbersFor(slot)
                when (hint.technique) {
                    Technique.ONLY_ONE_OF_LENGTH ->
                        assertEquals(1, p.numbers.byLength[slot.length].count { !session.board.isUsed(it) })
                    Technique.DIGIT_MATCH -> {
                        assertEquals(listOf(hint.number), fitting)
                        assertTrue(hint.evidence.isNotEmpty())
                    }
                    Technique.ONLY_ONE_PLACE -> assertEquals(listOf(slot), session.board.slotsFor(hint.number))
                    else -> assertTrue(hint.number in fitting)
                }
                session = session.play(session.board.place(slot, hint.number, false)!!)
                count++
            }
            assertTrue("$level", session.board.isSolved)
            assertTrue(count > 0)
        }
    }

    @Test
    fun `hints point at mistakes first`() {
        val slot = slots[0]
        val wrong = puzzle.numbers.byLength[slot.length].first { it != puzzle.numberInSlot[0] }
        val hint = HintFinder.find(PlaySession.start(puzzle).place(0, wrong).board)
        assertNotNull(hint)
        assertTrue(hint is Hint.Mistake && hint.cells.isNotEmpty())
    }
}
