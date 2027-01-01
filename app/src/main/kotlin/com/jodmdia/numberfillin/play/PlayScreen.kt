package com.jodmdia.numberfillin.play

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.ResultRoute
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.common.ConfirmDialog
import com.jodmdia.numberfillin.common.formatTime
import com.jodmdia.numberfillin.common.packLabel
import com.jodmdia.numberfillin.common.puzzleLabel
import com.jodmdia.numberfillin.common.rememberTouchExploration
import com.jodmdia.numberfillin.data.Settings
import com.jodmdia.numberfillin.engine.Board
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.GridMarks
import com.jodmdia.numberfillin.ui.GridView
import com.jodmdia.numberfillin.ui.IconAction
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.PageHeader
import com.jodmdia.numberfillin.ui.PageIcons
import com.jodmdia.numberfillin.ui.PuzzleGrid

@Composable
fun PlayRouteScreen(
    ads: AdsManager,
    onBack: () -> Unit,
    onSolved: (ResultRoute) -> Unit,
    onPrint: (PuzzleId) -> Unit,
    onHowTo: () -> Unit,
    viewModel: PlayViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val haptics = LocalHapticFeedback.current
    val snackbar = remember { SnackbarHostState() }
    var note by remember { mutableStateOf<Note?>(null) }
    val noteText = note?.let { noteText(it) }

    LifecycleResumeEffect(viewModel) {
        viewModel.onResume()
        onPauseOrDispose { viewModel.onPause() }
    }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PlayEvent.Show -> note = event.note
                is PlayEvent.Solved -> onSolved(event.result)
                PlayEvent.Tap -> if (viewModel.settings.value.vibration) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }
    LaunchedEffect(note, noteText) {
        if (noteText != null) {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(noteText)
            note = null
        }
    }
    if (settings.keepScreenOn) {
        val view = LocalView.current
        DisposableEffect(view) {
            view.keepScreenOn = true
            onDispose { view.keepScreenOn = false }
        }
    }
    val current = state
    if (current == null) {
        Box(Modifier.fillMaxSize().background(Page.colors.paper))
    } else {
        PlayScreen(
            state = current,
            settings = settings,
            actions = viewModel,
            onBack = onBack,
            onPrint = { onPrint(current.id) },
            onHowTo = onHowTo,
            onWatchAd = { activity?.let(viewModel::watchAd) },
            snackbar = snackbar,
            banner = { ads.Banner(it) },
        )
    }
}

@Composable
fun PlayScreen(
    state: PlayState,
    settings: Settings,
    actions: PlayActions,
    onBack: () -> Unit,
    onPrint: () -> Unit,
    onHowTo: () -> Unit,
    onWatchAd: () -> Unit,
    modifier: Modifier = Modifier,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    touchExploration: Boolean = rememberTouchExploration().value,
    banner: @Composable (Modifier) -> Unit = {},
) {
    val gridView = remember(state.id) { GridView() }
    val drag = remember { NumberDrag() }
    var screen by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var gridAt by remember { mutableStateOf<LayoutCoordinates?>(null) }

    fun drop(number: Int, at: Offset) {
        val grid = gridAt ?: return
        val page = screen ?: return
        gridView.cellAt(grid.localPositionOf(page, at), state.puzzle.size)?.let { actions.dropNumber(number, it) }
    }

    val grid: @Composable (Dp) -> Unit = { side ->
        PuzzleGrid(
            board = state.board,
            modifier = Modifier.size(side).onGloballyPositioned { gridAt = it }.testTag("grid"),
            marks = GridMarks(
                selectedSlot = state.selectedSlot,
                cursor = state.cursor.takeIf { state.keypad },
                matchingSlots = state.matchingSlots,
                conflicts = if (settings.markConflicts) state.board.conflictCells else emptySet(),
                mistakes = state.mistakes,
            ),
            view = gridView,
            largePrint = settings.largePrint,
            describeCell = if (touchExploration) cellDescriber(state.board) else null,
            onCellTap = actions::tapCell,
        )
    }
    val tools: @Composable () -> Unit = {
        ToolRow(state, actions, settings.leftHanded)
    }
    // The number list, the keypad or the hint panel. The banner never shares the page with the keypad.
    val lower: @Composable (Modifier) -> Unit = { area ->
        Column(area) {
            val panel = state.panel
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    panel != null -> HintPanelView(state, panel, actions, onWatchAd)
                    state.keypad -> Keypad(actions::typeDigit, Modifier.padding(top = 8.dp))
                    else -> NumberListPane(
                        state = state,
                        largePrint = settings.largePrint,
                        onNumber = actions::tapNumber,
                        modifier = Modifier.fillMaxSize(),
                        drag = drag,
                        screen = { screen },
                        onDropped = ::drop,
                    )
                }
            }
            // Hidden, not removed: otherwise every look at the keypad or a hint would ask for a new ad.
            banner(if (state.keypad || panel != null) Modifier.takeNoRoom() else Modifier)
        }
    }

    Box(modifier.fillMaxSize().background(Page.colors.paper).onGloballyPositioned { screen = it }) {
        Column(Modifier.fillMaxSize()) {
            PageHeader(
                title = puzzleLabel(state.id),
                backLabel = stringResource(R.string.back),
                onBack = onBack,
                actions = {
                    IconAction(
                        PageIcons.Zoom,
                        stringResource(R.string.zoom),
                        { gridView.step(state.cursor ?: state.slot?.start, state.puzzle.size) },
                    )
                    PlayMenu(state, actions, onPrint, onHowTo)
                },
            )
            BoxWithConstraints(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(WindowInsets.displayCutout)
                            .only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
                    )
                    .padding(horizontal = 12.dp),
            ) {
                val sideBySide = maxWidth > maxHeight || maxWidth >= 720.dp
                if (sideBySide) {
                    val side = min(maxHeight - 16.dp, maxWidth * 0.6f)
                    val gridPane: @Composable () -> Unit = {
                        Box(Modifier.fillMaxHeight(), contentAlignment = Alignment.Center) { grid(side) }
                    }
                    Row(Modifier.fillMaxSize()) {
                        if (!settings.leftHanded) {
                            gridPane()
                            Spacer(Modifier.width(16.dp))
                        }
                        Column(Modifier.weight(1f).fillMaxHeight().padding(top = 8.dp)) {
                            PackLine(state, settings.showTimer)
                            tools()
                            lower(Modifier.weight(1f))
                        }
                        if (settings.leftHanded) {
                            Spacer(Modifier.width(16.dp))
                            gridPane()
                        }
                    }
                } else {
                    val side = min(maxWidth, maxHeight * 0.56f)
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        PackLine(state, settings.showTimer)
                        grid(side)
                        tools()
                        lower(Modifier.weight(1f))
                    }
                }
            }
        }
        SnackbarHost(
            snackbar,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.navigationBars),
        )
        drag.number?.let { number ->
            DraggedNumber(
                number,
                Modifier
                    .offset { IntOffset(drag.position.x.toInt() - 40.dp.roundToPx(), drag.position.y.toInt() - 64.dp.roundToPx()) }
                    .sizeIn(minWidth = 48.dp),
            )
        }
    }
}

private fun Modifier.takeNoRoom() = layout { measurable, constraints ->
    measurable.measure(constraints.copy(minWidth = 0, minHeight = 0, maxHeight = Constraints.Infinity))
    layout(0, 0) { }
}

@Composable
private fun PackLine(state: PlayState, showTimer: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            packLabel(state.id.size, state.id.level),
            style = MaterialTheme.typography.bodyMedium,
            color = Page.colors.softInk,
            modifier = Modifier.weight(1f),
        )
        if (showTimer) Text(formatTime(state.elapsedMillis), style = MaterialTheme.typography.titleSmall, maxLines = 1)
    }
}

@Composable
private fun PlayMenu(state: PlayState, actions: PlayActions, onPrint: () -> Unit, onHowTo: () -> Unit) {
    var open by remember { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf(false) }
    Box {
        IconAction(PageIcons.More, stringResource(R.string.more_options), { open = true })
        DropdownMenu(open, { open = false }, containerColor = Page.colors.sheet) {
            @Composable
            fun item(text: Int, action: () -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(text), style = MaterialTheme.typography.bodyLarge) },
                onClick = {
                    open = false
                    action()
                },
            )
            if (!state.solved) item(R.string.check_grid, actions::check)
            if (state.board.hasPencil && !state.solved) {
                item(R.string.ink_pencil) { actions.finishPencil(true) }
                item(R.string.clear_pencil) { actions.finishPencil(false) }
            }
            item(R.string.print_puzzle, onPrint)
            item(R.string.reset_puzzle) { asking = true }
            item(R.string.how_to_play, onHowTo)
        }
    }
    if (asking) {
        ConfirmDialog(
            title = stringResource(R.string.reset_question),
            text = stringResource(R.string.reset_explained),
            confirm = stringResource(R.string.reset_puzzle),
            onConfirm = {
                asking = false
                actions.reset()
            },
            onDismiss = { asking = false },
        )
    }
}

/** Words for one cell, for TalkBack. */
@Composable
fun cellDescriber(board: Board): (Int) -> String {
    val resources = LocalResources.current
    return { cell ->
        val n = board.puzzle.size
        val digit = board.entries.digit(cell)
        var text = if (digit < 0) {
            resources.getString(R.string.cell_empty, cell / n + 1, cell % n + 1)
        } else {
            resources.getString(R.string.cell_digit, cell / n + 1, cell % n + 1, digit)
        }
        if (board.puzzle.isPrinted(cell)) text = resources.getString(R.string.cell_printed, text)
        if (board.entries.isPencil(cell)) text = resources.getString(R.string.cell_pencil, text)
        if (cell in board.conflictCells) text = resources.getString(R.string.cell_conflict, text)
        text
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun PlayPhonePreview() {
    FillInTheme {
        PlayScreen(PlaySamples.middle(), Settings(), PlayActions.None, {}, {}, {}, {}, touchExploration = false)
    }
}

@Preview(widthDp = 1280, heightDp = 800)
@Composable
private fun PlayTabletPreview() {
    FillInTheme {
        PlayScreen(PlaySamples.middle(), Settings(), PlayActions.None, {}, {}, {}, {}, touchExploration = false)
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun PlayKeypadPreview() {
    FillInTheme(dark = true) {
        PlayScreen(PlaySamples.middle().copy(keypad = true, cursor = 0, selectedSlot = 0), Settings(), PlayActions.None, {}, {}, {}, {}, touchExploration = false)
    }
}
