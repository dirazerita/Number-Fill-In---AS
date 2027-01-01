package com.jodmdia.numberfillin.play

import com.jodmdia.numberfillin.engine.Direction
import com.jodmdia.numberfillin.engine.Hint
import com.jodmdia.numberfillin.engine.HintFinder
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PlaySession
import com.jodmdia.numberfillin.engine.PuzzleGenerator
import com.jodmdia.numberfillin.engine.PuzzleId

/** Real puzzles in typical states, for previews and screenshot tests. */
object PlaySamples {
    fun middle(size: Int = 11, level: Level = Level.MEDIUM, share: Float = 0.6f): PlayState {
        val id = PuzzleId.Pack(size, level, 12)
        val puzzle = PuzzleGenerator.generate(size, level, id.seed)
        var session = PlaySession.start(puzzle)
        val slots = puzzle.pattern.slots
        val across = slots.filter { it.direction == Direction.ACROSS }
        for (slot in across.take((across.size * share).toInt())) {
            val move = session.board.place(slot, puzzle.numberInSlot[slot.index], pencil = slot.index % 7 == 3) ?: continue
            session = session.play(move)
        }
        val open = slots.first { session.board.reading[it.index] < 0 }
        return PlayState(id, session, elapsedMillis = 462_000, selectedSlot = open.index, cursor = open.start)
    }

    fun hint(): PlayState = middle().let { state ->
        val hint = HintFinder.find(state.board)!!
        state.copy(panel = HintPanel.Explain(hint), hintsLeft = 2, selectedSlot = (hint as? Hint.Next)?.slot)
    }

    fun offer(): PlayState = middle().copy(panel = HintPanel.Offer(OfferMessage.NO_AD), hintsLeft = 0)
}
