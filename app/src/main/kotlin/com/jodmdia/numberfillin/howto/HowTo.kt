package com.jodmdia.numberfillin.howto

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.common.PageColumn
import com.jodmdia.numberfillin.common.rememberTouchExploration
import com.jodmdia.numberfillin.engine.Hint
import com.jodmdia.numberfillin.engine.HintFinder
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PlaySession
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.engine.Tutorial
import com.jodmdia.numberfillin.play.NumberListPane
import com.jodmdia.numberfillin.play.PlayLogic
import com.jodmdia.numberfillin.play.PlayState
import com.jodmdia.numberfillin.play.TapResult
import com.jodmdia.numberfillin.play.cellDescriber
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.GridMarks
import com.jodmdia.numberfillin.ui.InkButton
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.PaperButton
import com.jodmdia.numberfillin.ui.PuzzleGrid

private fun freshState() = PlayState(PuzzleId.Pack(5, Level.EASY, 1), PlaySession.start(Tutorial.puzzle))

/** Keeps the placed slots over rotation and process death. */
private val TutorialSaver = Saver<PlayState, List<Int>>(
    save = { state -> Tutorial.puzzle.pattern.slots.map { it.index }.filter { state.board.reading[it] >= 0 } },
    restore = { slots ->
        slots.fold(freshState()) { state, slot ->
            val puzzle = Tutorial.puzzle
            val move = state.board.place(puzzle.pattern.slots[slot], puzzle.numberInSlot[slot], pencil = false)
            if (move == null) state else state.copy(session = state.session.play(move))
        }
    },
)

/** Interactive 5x5 puzzle. The player can only put numbers where they belong, so nothing can go wrong. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HowToScreen(onBack: () -> Unit, onStart: () -> Unit, modifier: Modifier = Modifier) {
    var state by rememberSaveable(stateSaver = TutorialSaver) { mutableStateOf(freshState()) }
    val next = remember(state.session) { HintFinder.find(state.board) as? Hint.Next }
    val touch by rememberTouchExploration()

    fun handle(result: TapResult) {
        when (result) {
            is TapResult.Select -> state = result.state
            is TapResult.Play -> {
                val played = PlayLogic.apply(result, state.session)
                // A wrong number simply stays in the list.
                state = if (played.board.wrongCells().isEmpty()) played else state.copy(selectedNumber = null)
            }
            else -> Unit
        }
    }

    PageColumn(stringResource(R.string.how_to_play), onBack, modifier) {
        Text(stringResource(R.string.how_rule), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .background(Page.colors.selection)
                .padding(14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite }
                .testTag("instruction"),
        ) {
            val text = when {
                state.solved -> R.string.how_done
                state.slot == null || state.board.reading[state.selectedSlot!!] >= 0 -> R.string.how_tap_space
                else -> R.string.how_tap_number
            }
            Text(stringResource(text), style = MaterialTheme.typography.titleMedium)
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PuzzleGrid(
                board = state.board,
                modifier = Modifier.size(260.dp).testTag("grid"),
                marks = GridMarks(
                    selectedSlot = state.selectedSlot,
                    matchingSlots = if (state.selectedSlot == null && state.selectedNumber == null) setOfNotNull(next?.slot) else state.matchingSlots,
                ),
                describeCell = if (touch) cellDescriber(state.board) else null,
                onCellTap = { cell ->
                    val marked = next?.slot?.let { Tutorial.puzzle.pattern.slots[it] }
                    if (marked != null && state.selectedNumber == null && cell in marked.cells) {
                        state = state.copy(selectedSlot = marked.index, cursor = cell)
                    } else {
                        handle(PlayLogic.tapCell(state, cell))
                    }
                },
            )
            if (!state.solved) {
                NumberListPane(
                    state = state,
                    largePrint = false,
                    onNumber = { handle(PlayLogic.tapNumber(state, it)) },
                    modifier = Modifier.widthIn(min = 260.dp, max = 340.dp).height(300.dp),
                )
            }
        }
        Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.how_other_way), style = MaterialTheme.typography.bodyLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                InkButton(stringResource(R.string.how_start), onStart)
                if (state.session.cursor > 0) PaperButton(stringResource(R.string.how_again), { state = freshState() })
            }
        }
    }
}

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun HowToPreview() {
    FillInTheme { HowToScreen({}, {}) }
}
