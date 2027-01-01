package com.jodmdia.numberfillin.engine

sealed interface Hint {
    /** Something in the grid is wrong, so logic cannot go on. [cells] are the wrong digits. */
    data class Mistake(val cells: Set<Int>) : Hint

    /** The next step. [evidence] are positions in the slot whose digits already stand in the grid. */
    data class Next(val technique: Technique, val slot: Int, val number: Int, val evidence: List<Int>) : Hint {
        override fun toString(): String = "$technique slot=$slot number=$number evidence=$evidence"
    }
}

object HintFinder {
    /** Finds the easiest true statement about the grid. Null when nothing is left to fill. */
    fun find(board: Board): Hint? {
        val wrong = board.wrongCells()
        if (wrong.isNotEmpty()) return Hint.Mistake(wrong)
        if (board.isSolved) return null
        val step = LogicSolver(board.puzzle).nextStep(board.entries.digits()) ?: return null
        return Hint.Next(step.technique, step.slot, step.number, step.evidence.toList())
    }
}
