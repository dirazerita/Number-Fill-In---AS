package com.jodmdia.numberfillin.engine

/** A grid with its full history. [cursor] moves are applied, later ones can be redone. */
class PlaySession private constructor(
    val puzzle: Puzzle,
    val board: Board,
    private val history: List<Move>,
    val cursor: Int,
) {
    val canUndo: Boolean get() = cursor > 0
    val canRedo: Boolean get() = cursor < history.size

    /** The applied move that undo would take back. */
    val lastMove: Move? get() = history.getOrNull(cursor - 1)

    /** Applies [move]. Moves that were undone before are gone afterwards. */
    fun play(move: Move): PlaySession = PlaySession(
        puzzle,
        Board(puzzle, board.entries.apply(move)),
        history.subList(0, cursor) + move,
        cursor + 1,
    )

    fun undo(): PlaySession {
        if (!canUndo) return this
        return PlaySession(puzzle, Board(puzzle, board.entries.revert(history[cursor - 1])), history, cursor - 1)
    }

    fun redo(): PlaySession {
        if (!canRedo) return this
        return PlaySession(puzzle, Board(puzzle, board.entries.apply(history[cursor])), history, cursor + 1)
    }

    companion object {
        fun start(puzzle: Puzzle): PlaySession = PlaySession(puzzle, Board(puzzle, Entries.start(puzzle)), emptyList(), 0)

        /**
         * Rebuilds a session from storage. The grid is replayed from the moves, so it always matches
         * the history. Null when the stored moves do not fit this puzzle.
         */
        fun restore(puzzle: Puzzle, history: List<Move>, cursor: Int): PlaySession? {
            if (cursor !in 0..history.size) return null
            var entries = Entries.start(puzzle)
            for (move in history) {
                if (move.changes.any { it.cell !in 0 until puzzle.pattern.cellCount || !puzzle.pattern.isWhite(it.cell) || puzzle.isPrinted(it.cell) }) return null
            }
            for (i in 0 until cursor) entries = entries.apply(history[i])
            return PlaySession(puzzle, Board(puzzle, entries), history, cursor)
        }
    }
}
