package com.jodmdia.numberfillin.play

import com.jodmdia.numberfillin.engine.Board
import com.jodmdia.numberfillin.engine.Direction
import com.jodmdia.numberfillin.engine.Move
import com.jodmdia.numberfillin.engine.NumberList
import com.jodmdia.numberfillin.engine.PlaySession

/**
 * Turns taps into moves. Pure functions, shared by the play screen and the tutorial.
 * A result with a move has not been applied yet.
 */
sealed interface TapResult {
    /** Only the selection changed. */
    data class Select(val state: PlayState) : TapResult

    /** The grid changes. [after] is the state once [move] is played. */
    data class Play(val move: Move, val after: PlayState) : TapResult
    data class Refuse(val note: Note) : TapResult
    data object Nothing : TapResult
}

object PlayLogic {

    fun tapCell(state: PlayState, cell: Int): TapResult {
        val pattern = state.puzzle.pattern
        if (!pattern.isWhite(cell)) return TapResult.Nothing
        val number = state.selectedNumber
        if (number != null && !state.board.isUsed(number)) {
            val target = state.board.slotsFor(number).filter { cell in it.cells }
            val slot = target.firstOrNull { it.direction == Direction.ACROSS } ?: target.firstOrNull()
            if (slot != null) return place(state, slot.index, number)
        }
        val across = pattern.slotAt(cell, Direction.ACROSS)
        val down = pattern.slotAt(cell, Direction.DOWN)
        val current = state.slot
        val next = when {
            current == null || cell !in current.cells -> if (current?.direction == Direction.DOWN) down ?: across else across ?: down
            // A second tap on the same cell turns the direction.
            cell == state.cursor -> if (current.direction == Direction.ACROSS) down ?: across else across ?: down
            else -> current
        }
        return TapResult.Select(state.copy(selectedSlot = next?.index, cursor = cell, selectedNumber = null))
    }

    fun tapNumber(state: PlayState, number: Int): TapResult {
        val board = state.board
        val length = NumberList.lengthOf(number)
        val used = board.slotOf(number)
        val slot = state.slot
        return when {
            // Show where a used number stands.
            used != null -> TapResult.Select(
                state.copy(selectedSlot = used, cursor = state.puzzle.pattern.slots[used].start, selectedNumber = null),
            )
            slot != null && slot.length == length && !state.solved -> place(state, slot.index, number)
            state.selectedNumber == number -> TapResult.Select(state.copy(selectedNumber = null))
            else -> TapResult.Select(state.copy(selectedNumber = number, selectedSlot = null, cursor = null))
        }
    }

    fun dropNumber(state: PlayState, number: Int, cell: Int): TapResult {
        val pattern = state.puzzle.pattern
        if (state.board.isUsed(number) || !pattern.isWhite(cell)) return TapResult.Nothing
        val length = NumberList.lengthOf(number)
        val here = listOfNotNull(pattern.slotAt(cell, Direction.ACROSS), pattern.slotAt(cell, Direction.DOWN))
            .filter { it.length == length }
        if (here.isEmpty()) return TapResult.Refuse(Note.WrongLength(number, length))
        val fitting = here.firstOrNull { number in state.board.numbersFor(it) } ?: return TapResult.Refuse(Note.DoesNotFit(number))
        return place(state, fitting.index, number)
    }

    private fun place(state: PlayState, slot: Int, number: Int): TapResult {
        val target = state.puzzle.pattern.slots[slot]
        if (number !in state.board.numbersFor(target)) return TapResult.Refuse(Note.DoesNotFit(number))
        val move = state.board.place(target, number, state.pencil) ?: return TapResult.Nothing
        return TapResult.Play(move, state.copy(selectedSlot = null, cursor = null, selectedNumber = null))
    }

    fun typeDigit(state: PlayState, digit: Int): TapResult {
        val cell = state.cursor ?: return TapResult.Nothing
        val next = nextCell(state.board, state, cell)
        val move = state.board.type(cell, digit, state.pencil)
            ?: return TapResult.Select(state.copy(cursor = next))
        return TapResult.Play(move, state.copy(cursor = next))
    }

    private fun nextCell(board: Board, state: PlayState, cell: Int): Int {
        val cells = state.slot?.cells ?: return cell
        val at = cells.indexOf(cell)
        return (at + 1 until cells.size).map { cells[it] }.firstOrNull { board.entries.digit(it) < 0 }
            ?: cells.getOrNull(at + 1)
            ?: cell
    }

    /** With the keypad open this clears one cell and steps back, else it clears the whole slot. */
    fun erase(state: PlayState): TapResult {
        val cell = state.cursor ?: return TapResult.Nothing
        val slot = state.slot
        if (!state.keypad) {
            val move = slot?.let { state.board.eraseSlot(it) } ?: return TapResult.Nothing
            return TapResult.Play(move, state)
        }
        val before = slot?.cells?.let { it.getOrNull(it.indexOf(cell) - 1) } ?: cell
        val move = state.board.eraseCell(cell) ?: return TapResult.Select(state.copy(cursor = before))
        return TapResult.Play(move, state.copy(cursor = before))
    }

    fun apply(result: TapResult.Play, session: PlaySession): PlayState =
        result.after.copy(session = session.play(result.move), mistakes = emptySet())
}
