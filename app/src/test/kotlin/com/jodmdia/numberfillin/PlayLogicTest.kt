package com.jodmdia.numberfillin

import com.jodmdia.numberfillin.engine.Direction
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PlaySession
import com.jodmdia.numberfillin.engine.PuzzleGenerator
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.play.Note
import com.jodmdia.numberfillin.play.PlayLogic
import com.jodmdia.numberfillin.play.PlayState
import com.jodmdia.numberfillin.play.TapResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayLogicTest {
    private val puzzle = PuzzleGenerator.generate(9, Level.MEDIUM, 21)
    private val start = PlayState(PuzzleId.Pack(9, Level.MEDIUM, 1), PlaySession.start(puzzle))
    private val slots = puzzle.pattern.slots

    private fun PlayState.then(result: TapResult): PlayState = when (result) {
        is TapResult.Select -> result.state
        is TapResult.Play -> PlayLogic.apply(result, session)
        else -> this
    }

    @Test
    fun `slot first, then number`() {
        val slot = slots.first { it.direction == Direction.ACROSS }
        var state = start.then(PlayLogic.tapCell(start, slot.cells[1]))
        assertEquals(slot.index, state.selectedSlot)
        assertTrue(puzzle.numberInSlot[slot.index] in state.matchingNumbers)
        state = state.then(PlayLogic.tapNumber(state, puzzle.numberInSlot[slot.index]))
        assertEquals(puzzle.numberInSlot[slot.index], state.board.reading[slot.index])
        assertNull(state.selectedSlot)
    }

    @Test
    fun `number first, then slot`() {
        val slot = slots.last()
        val number = puzzle.numberInSlot[slot.index]
        var state = start.then(PlayLogic.tapNumber(start, number))
        assertEquals(number, state.selectedNumber)
        assertTrue(slot.index in state.matchingSlots)
        // The last down slot ends in the last row, where no across slot of the same length may win.
        val cell = slot.cells.first { c -> puzzle.pattern.slotAt(c, Direction.ACROSS)?.length != slot.length }
        state = state.then(PlayLogic.tapCell(state, cell))
        assertEquals(slot.index, state.board.slotOf(number))
    }

    @Test
    fun `second tap on a cell turns the direction`() {
        val cell = slots[0].cells[0]
        val once = start.then(PlayLogic.tapCell(start, cell))
        val twice = once.then(PlayLogic.tapCell(once, cell))
        assertEquals(Direction.ACROSS, once.slot!!.direction)
        assertEquals(Direction.DOWN, twice.slot!!.direction)
    }

    @Test
    fun `a used number shows its place and is not moved`() {
        val placed = start.then(PlayLogic.tapCell(start, slots[0].cells[0])).let { it.then(PlayLogic.tapNumber(it, puzzle.numberInSlot[0])) }
        val result = PlayLogic.tapNumber(placed, puzzle.numberInSlot[0])
        assertTrue(result is TapResult.Select && result.state.selectedSlot == 0)
    }

    @Test
    fun `a number that contradicts the grid is refused`() {
        val across = slots[0]
        val down = puzzle.pattern.crossing(across, across.cells[0])!!
        val placed = start.copy(session = start.session.play(start.board.place(across, puzzle.numberInSlot[0], false)!!))
        val wrong = puzzle.numbers.byLength[down.length].firstOrNull { it !in placed.board.numbersFor(down) && !placed.board.isUsed(it) } ?: return
        val result = PlayLogic.tapNumber(placed.copy(selectedSlot = down.index), wrong)
        assertEquals(TapResult.Refuse(Note.DoesNotFit(wrong)), result)
    }

    @Test
    fun `dropping finds the slot with the right length`() {
        val slot = slots[2]
        val number = puzzle.numberInSlot[2]
        val cell = slot.cells.first { c -> puzzle.pattern.crossing(slot, c)?.length != slot.length }
        val state = start.then(PlayLogic.dropNumber(start, number, cell))
        assertEquals(2, state.board.slotOf(number))
        val length = slot.length
        val other = (0 until 81).first { c ->
            puzzle.pattern.isWhite(c) && Direction.entries.none { puzzle.pattern.slotAt(c, it)?.length == length }
        }
        assertEquals(TapResult.Refuse(Note.WrongLength(number, length)), PlayLogic.dropNumber(start, number, other))
    }

    @Test
    fun `typing walks through the slot and erasing walks back`() {
        val slot = slots[0]
        var state = start.copy(selectedSlot = 0, cursor = slot.cells[0], keypad = true)
        for (cell in slot.cells) state = state.then(PlayLogic.typeDigit(state, puzzle.solution[cell]))
        assertEquals(puzzle.numberInSlot[0], state.board.reading[0])
        assertEquals(slot.cells.last(), state.cursor)
        state = state.then(PlayLogic.erase(state))
        assertEquals(-1, state.board.entries.digit(slot.cells.last()))
        assertEquals(slot.cells[slot.length - 2], state.cursor)
    }

    @Test
    fun `pencil writes pencil`() {
        val state = start.copy(pencil = true, selectedSlot = 0)
        val after = state.then(PlayLogic.tapNumber(state, puzzle.numberInSlot[0]))
        assertTrue(after.board.isPencilled(puzzle.numberInSlot[0]))
    }
}
