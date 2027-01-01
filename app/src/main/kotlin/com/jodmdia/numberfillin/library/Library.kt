package com.jodmdia.numberfillin.library

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jodmdia.numberfillin.LibraryRoute
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.common.ConfirmDialog
import com.jodmdia.numberfillin.common.formatTime
import com.jodmdia.numberfillin.common.label
import com.jodmdia.numberfillin.common.puzzleLabel
import com.jodmdia.numberfillin.common.sizeLabel
import com.jodmdia.numberfillin.data.GameRepository
import com.jodmdia.numberfillin.data.PuzzleSummary
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.IconAction
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.PageHeader
import com.jodmdia.numberfillin.ui.PageIcons
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.ceil
import kotlin.math.max
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

data class LibraryState(
    val size: Int,
    val level: Level,
    /** Null while loading. */
    val puzzles: List<PuzzleSummary>? = null,
    val removed: Int = 0,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel @Inject constructor(private val handle: SavedStateHandle, private val games: GameRepository) : ViewModel() {
    private val size = handle.toRoute<LibraryRoute>().size
    private val level = handle.getStateFlow(LEVEL, Level.EASY.name)

    val state: StateFlow<LibraryState> = level.flatMapLatest { name ->
        val level = Level.valueOf(name)
        games.pack(size, level).map { all ->
            val (removed, shown) = all.partition { it.removed }
            LibraryState(size, level, shown, removed.size)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryState(size, Level.valueOf(level.value)))

    fun choose(level: Level) {
        handle[LEVEL] = level.name
    }

    fun reset(id: PuzzleId) {
        games.reset(id)
    }

    fun remove(id: PuzzleId) {
        games.remove(id)
    }

    fun bringBack() {
        games.bringBackRemoved(size, Level.valueOf(level.value))
    }

    private companion object {
        const val LEVEL = "level"
    }
}

@Composable
fun LibraryRouteScreen(
    onBack: () -> Unit,
    onPlay: (PuzzleId) -> Unit,
    onPrint: (List<PuzzleId>) -> Unit,
    nativeAd: @Composable (Modifier) -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LibraryScreen(
        state, onBack, viewModel::choose, onPlay, viewModel::reset, viewModel::remove, viewModel::bringBack, onPrint,
        nativeAd = nativeAd,
    )
}

private sealed interface Line {
    data class Puzzle(val summary: PuzzleSummary) : Line
    data class Ad(val index: Int) : Line
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LibraryScreen(
    state: LibraryState,
    onBack: () -> Unit,
    onLevel: (Level) -> Unit,
    onPlay: (PuzzleId) -> Unit,
    onReset: (PuzzleId) -> Unit,
    onRemove: (PuzzleId) -> Unit,
    onBringBack: () -> Unit,
    onPrint: (List<PuzzleId>) -> Unit,
    modifier: Modifier = Modifier,
    nativeAd: (@Composable (Modifier) -> Unit)? = null,
) {
    Column(modifier.fillMaxSize().background(Page.colors.paper)) {
        PageHeader(sizeLabel(state.size), stringResource(R.string.back), onBack) {
            if (state.removed > 0) {
                var open by remember { mutableStateOf(false) }
                Box {
                    IconAction(PageIcons.More, stringResource(R.string.more_options), { open = true })
                    DropdownMenu(open, { open = false }, containerColor = Page.colors.sheet) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.bring_back_removed), style = MaterialTheme.typography.bodyLarge) },
                            onClick = {
                                open = false
                                onBringBack()
                            },
                        )
                    }
                }
            }
        }
        Column(
            Modifier
                .weight(1f)
                .windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Horizontal))
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LevelTabs(state.level, onLevel, Modifier.widthIn(max = 720.dp).padding(horizontal = 20.dp))
            val puzzles = state.puzzles
            if (puzzles != null && puzzles.isEmpty()) {
                Text(
                    stringResource(R.string.library_all_removed),
                    Modifier.padding(24.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (!puzzles.isNullOrEmpty()) PuzzleLines(state, puzzles, onPlay, onReset, onRemove, onPrint, nativeAd)
        }
    }
}

@Composable
private fun PuzzleLines(
    state: LibraryState,
    puzzles: List<PuzzleSummary>,
    onPlay: (PuzzleId) -> Unit,
    onReset: (PuzzleId) -> Unit,
    onRemove: (PuzzleId) -> Unit,
    onPrint: (List<PuzzleId>) -> Unit,
    nativeAd: (@Composable (Modifier) -> Unit)?,
) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val spacing = adSpacing(maxHeight)
        val lines = remember(puzzles, nativeAd != null, spacing) {
            buildList {
                puzzles.forEachIndexed { i, puzzle ->
                    add(Line.Puzzle(puzzle))
                    if (nativeAd != null && (i + 1) % spacing == 0) add(Line.Ad((i + 1) / spacing))
                }
            }
        }
        val listState = rememberLazyListState()
        StartAtNextOpen(state, lines, listState)
        LazyColumn(
            Modifier.widthIn(max = 720.dp).fillMaxSize().testTag("puzzles"),
            listState,
            contentPadding = WindowInsets.navigationBars.only(WindowInsetsSides.Bottom).asPaddingValues(),
        ) {
            items(lines, key = { if (it is Line.Puzzle) it.summary.id.key else "ad-${(it as Line.Ad).index}" }) { line ->
                when (line) {
                    is Line.Puzzle -> PuzzleLine(line.summary, onPlay, onReset, onRemove) { four ->
                        val from = puzzles.indexOf(line.summary)
                        onPrint(puzzles.subList(from, minOf(puzzles.size, from + if (four) 4 else 1)).map { it.id })
                    }
                    is Line.Ad -> nativeAd?.invoke(Modifier.padding(horizontal = 20.dp))
                }
            }
        }
    }
}

/** One ad after every 12 rows, or further apart on a screen so tall that two could be seen at once. */
internal fun adSpacing(height: Dp): Int = max(12, ceil(height.value / ROW_HEIGHT).toInt() + 1)

private const val ROW_HEIGHT = 64f

/** Opens a pack at the first puzzle that is not solved yet, but never moves the list afterwards. */
@Composable
private fun StartAtNextOpen(state: LibraryState, lines: List<Line>, listState: LazyListState) {
    var placedFor by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.level) {
        if (placedFor == state.level.name) return@LaunchedEffect
        placedFor = state.level.name
        val first = lines.indexOfFirst { it is Line.Puzzle && !it.summary.everSolved }
        listState.scrollToItem(max(0, first - 1))
    }
}

/** Four in a row, or two or one when the longest word needs the room. */
@Composable
private fun LevelTabs(selected: Level, onLevel: (Level) -> Unit, modifier: Modifier) {
    val labels = Level.entries.map { stringResource(it.label) }
    val style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    BoxWithConstraints(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val widest = remember(labels, density) { labels.maxOf { measurer.measure(it, style, softWrap = false).size.width } }
        val needed = with(density) { widest.toDp() } + 18.dp
        val columns = listOf(4, 2).firstOrNull { needed * it <= maxWidth } ?: 1
        Column(Modifier.selectableGroup()) {
            for (row in Level.entries.chunked(columns)) {
                Row(Modifier.fillMaxWidth()) {
                    for (level in row) LevelTab(labels[level.ordinal], level == selected, style, Modifier.weight(1f)) { onLevel(level) }
                }
            }
        }
    }
}

@Composable
private fun LevelTab(label: String, on: Boolean, style: TextStyle, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .then(if (on) Modifier.background(Page.colors.ink) else Modifier.border(1.dp, Page.colors.softInk))
            .selectable(on, role = Role.Tab, onClick = onClick)
            .padding(8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = style,
            fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
            color = if (on) Page.colors.paper else Page.colors.ink,
            maxLines = 1,
            softWrap = false,
        )
    }
}

@Composable
private fun PuzzleLine(
    puzzle: PuzzleSummary,
    onPlay: (PuzzleId) -> Unit,
    onReset: (PuzzleId) -> Unit,
    onRemove: (PuzzleId) -> Unit,
    onPrint: (four: Boolean) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var asking by rememberSaveable { mutableStateOf<String?>(null) }
    Column(Modifier.padding(horizontal = 20.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 63.dp).clickable(role = Role.Button) { onPlay(puzzle.id) },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(34.dp), contentAlignment = Alignment.CenterStart) {
                if (puzzle.everSolved) Icon(PageIcons.Check, contentDescription = null, Modifier.size(24.dp), tint = Page.colors.accent)
                else if (puzzle.started) Icon(PageIcons.Pencil, contentDescription = null, Modifier.size(22.dp))
            }
            Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                Text(puzzleLabel(puzzle.id), style = MaterialTheme.typography.titleMedium)
                Text(
                    when {
                        puzzle.started -> stringResource(R.string.state_started, puzzle.percent)
                        puzzle.everSolved -> stringResource(R.string.state_solved, formatTime(puzzle.bestMillis ?: 0))
                        else -> stringResource(R.string.state_new)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = Page.colors.softInk,
                )
            }
            Box {
                IconAction(PageIcons.More, stringResource(R.string.more_options), { menu = true })
                DropdownMenu(menu, { menu = false }, containerColor = Page.colors.sheet) {
                    @Composable
                    fun item(text: Int, action: () -> Unit) = DropdownMenuItem(
                        text = { Text(stringResource(text), style = MaterialTheme.typography.bodyLarge) },
                        onClick = {
                            menu = false
                            action()
                        },
                    )
                    item(R.string.print_puzzle) { onPrint(false) }
                    item(R.string.print_four) { onPrint(true) }
                    if (puzzle.started || puzzle.finished) item(R.string.reset_puzzle) { asking = RESET }
                    item(R.string.remove_puzzle) { asking = REMOVE }
                }
            }
        }
        HorizontalDivider(color = Page.colors.rule)
    }
    when (asking) {
        RESET -> ConfirmDialog(
            stringResource(R.string.reset_question), stringResource(R.string.reset_explained), stringResource(R.string.reset_puzzle),
            onConfirm = {
                asking = null
                onReset(puzzle.id)
            },
            onDismiss = { asking = null },
        )
        REMOVE -> ConfirmDialog(
            stringResource(R.string.remove_question), stringResource(R.string.remove_explained), stringResource(R.string.remove_puzzle),
            onConfirm = {
                asking = null
                onRemove(puzzle.id)
            },
            onDismiss = { asking = null },
        )
    }
}

private const val RESET = "reset"
private const val REMOVE = "remove"

object LibrarySamples {
    fun state(): LibraryState = LibraryState(
        13, Level.MEDIUM,
        List(30) { i ->
            PuzzleSummary(
                PuzzleId.Pack(13, Level.MEDIUM, i + 1), percent = if (i == 3) 62 else 0, finished = i < 3, everSolved = i < 3,
                bestMillis = if (i < 3) 754_000L - i * 61_000 else null, removed = false, started = i == 3,
            )
        },
        removed = 1,
    )
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun LibraryPreview() {
    FillInTheme { LibraryScreen(LibrarySamples.state(), {}, {}, {}, {}, {}, {}, {}) }
}
