package com.jodmdia.numberfillin.play

import com.jodmdia.numberfillin.engine.Hint
import com.jodmdia.numberfillin.engine.PlaySession
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.engine.Slot

/** What the panel over the number list shows. */
sealed interface HintPanel {
    data class Explain(val hint: Hint) : HintPanel

    /** No hints left. [message] says how the last try to get more went. */
    data class Offer(val message: OfferMessage? = null, val waiting: Boolean = false) : HintPanel
}

enum class OfferMessage { NO_AD, CLOSED_EARLY }

/** Short notes at the bottom of the screen. */
sealed interface Note {
    data object GridIsRight : Note
    data class GridIsWrong(val digits: Int) : Note
    data object NothingToCheck : Note
    data class DoesNotFit(val number: Int) : Note
    data class WrongLength(val number: Int, val length: Int) : Note
    data object AlreadySolved : Note
    data object HintsAdded : Note
}

/** The opened puzzle and everything that is selected. */
data class PlayState(
    val id: PuzzleId,
    val session: PlaySession,
    val elapsedMillis: Long = 0,
    val selectedSlot: Int? = null,
    val cursor: Int? = null,
    val selectedNumber: Int? = null,
    val pencil: Boolean = false,
    val keypad: Boolean = false,
    val mistakes: Set<Int> = emptySet(),
    val panel: HintPanel? = null,
    val hintsLeft: Int = FREE_HINTS,
) {
    val board get() = session.board
    val puzzle get() = session.puzzle
    val solved get() = session.board.isSolved

    val slot: Slot? get() = selectedSlot?.let { puzzle.pattern.slots[it] }

    /** Slots to point out for the selected number. */
    val matchingSlots: Set<Int>
        get() = selectedNumber?.let { number -> board.slotsFor(number).mapTo(HashSet()) { it.index } } ?: emptySet()

    /** Numbers to point out for the selected slot. */
    val matchingNumbers: Set<Int>
        get() = slot?.let { slot -> board.numbersFor(slot).filterTo(HashSet()) { !board.isUsed(it) } } ?: emptySet()

    companion object {
        const val FREE_HINTS = 3
        const val HINTS_PER_AD = 3
    }
}

/** What the player can do on the play screen. */
interface PlayActions {
    fun tapCell(cell: Int)
    fun tapNumber(number: Int)
    fun dropNumber(number: Int, cell: Int)
    fun typeDigit(digit: Int)
    fun erase()
    fun undo()
    fun redo()
    fun togglePencil()
    fun toggleKeypad()
    fun check()
    fun finishPencil(keep: Boolean)
    fun askHint()
    fun placeHint()
    fun closePanel()
    fun reset()

    object None : PlayActions {
        override fun tapCell(cell: Int) = Unit
        override fun tapNumber(number: Int) = Unit
        override fun dropNumber(number: Int, cell: Int) = Unit
        override fun typeDigit(digit: Int) = Unit
        override fun erase() = Unit
        override fun undo() = Unit
        override fun redo() = Unit
        override fun togglePencil() = Unit
        override fun toggleKeypad() = Unit
        override fun check() = Unit
        override fun finishPencil(keep: Boolean) = Unit
        override fun askHint() = Unit
        override fun placeHint() = Unit
        override fun closePanel() = Unit
        override fun reset() = Unit
    }
}
