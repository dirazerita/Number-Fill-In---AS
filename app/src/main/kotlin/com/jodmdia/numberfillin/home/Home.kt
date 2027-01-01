package com.jodmdia.numberfillin.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.common.formatDate
import com.jodmdia.numberfillin.common.packLabel
import com.jodmdia.numberfillin.common.puzzleLabel
import com.jodmdia.numberfillin.common.sizeLabel
import com.jodmdia.numberfillin.data.GameRepository
import com.jodmdia.numberfillin.data.PuzzleSummary
import com.jodmdia.numberfillin.engine.Board
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleGenerator
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.play.PlaySamples
import com.jodmdia.numberfillin.ui.ContentsRow
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.HeadingText
import com.jodmdia.numberfillin.ui.LARGE_TEXT
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.PageIcons
import com.jodmdia.numberfillin.ui.PaperCard
import com.jodmdia.numberfillin.ui.PatternThumbnail
import com.jodmdia.numberfillin.ui.SectionHeading
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import javax.inject.Inject

data class HomeState(
    val today: LocalDate,
    /** Most recent first. The first one gets the Continue card. */
    val started: List<PuzzleSummary> = emptyList(),
    val continuePicture: Board? = null,
    val dailyPicture: Board? = null,
    val dailySolved: Boolean = false,
    val solvedPerSize: Map<Int, Int> = emptyMap(),
    val loaded: Boolean = false,
)

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel @Inject constructor(private val games: GameRepository) : ViewModel() {
    private val day = MutableStateFlow(games.today())

    /** The date may have changed while the app was in the background. */
    fun refreshDay() {
        day.value = games.today()
    }

    private val started = games.started()

    private val continuePicture = started.flatMapLatest { list ->
        flow { emit(list.firstOrNull()?.let { games.preview(it.id) }) }
    }

    private val daily = day.flatMapLatest { date ->
        combine(
            flow { emit(games.preview(PuzzleId.Daily(date))) },
            games.month(date).map { date in it.onTime || date in it.late },
        ) { picture, solved -> Triple(date, picture, solved) }
    }

    val state: StateFlow<HomeState> = combine(started, continuePicture, daily, games.solvedPerPack()) { list, picture, (date, board, solved), perPack ->
        HomeState(
            today = date,
            started = list,
            continuePicture = picture,
            dailyPicture = board,
            dailySolved = solved,
            solvedPerSize = perPack.entries.groupBy({ it.key.first }, { it.value }).mapValues { it.value.sum() },
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState(games.today()))
}

interface HomeActions {
    fun play(id: PuzzleId)
    fun library(size: Int)
    fun calendar()
    fun statistics()
    fun settings()
    fun howTo()

    object None : HomeActions {
        override fun play(id: PuzzleId) = Unit
        override fun library(size: Int) = Unit
        override fun calendar() = Unit
        override fun statistics() = Unit
        override fun settings() = Unit
        override fun howTo() = Unit
    }
}

@Composable
fun HomeRouteScreen(actions: HomeActions, viewModel: HomeViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    androidx.lifecycle.compose.LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }
    HomeScreen(state, actions)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(state: HomeState, actions: HomeActions, modifier: Modifier = Modifier) {
    val bars = WindowInsets.systemBars.union(WindowInsets.displayCutout).asPaddingValues()
    val direction = LocalLayoutDirection.current
    LazyColumn(
        modifier.fillMaxSize().background(Page.colors.paper),
        contentPadding = PaddingValues(
            start = bars.calculateStartPadding(direction) + 20.dp,
            top = bars.calculateTopPadding() + 12.dp,
            end = bars.calculateEndPadding(direction) + 20.dp,
            bottom = bars.calculateBottomPadding() + 24.dp,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { Masthead(state.today, Modifier.width720()) }
        if (state.loaded) {
            item {
                FlowRow(
                    Modifier.width720().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val last = state.started.firstOrNull()
                    val card = Modifier.weight(1f).widthIn(min = 280.dp).fillMaxRowHeight()
                    if (last != null) {
                        PictureCard(
                            title = stringResource(R.string.home_continue),
                            line = puzzleLabel(last.id) + "\n" + packLabel(last.id.size, last.id.level),
                            detail = stringResource(R.string.home_percent, last.percent),
                            picture = state.continuePicture,
                            onClick = { actions.play(last.id) },
                            modifier = card,
                        )
                    }
                    val daily = PuzzleId.Daily(state.today)
                    PictureCard(
                        title = stringResource(R.string.daily_puzzle),
                        line = packLabel(daily.size, daily.level),
                        detail = if (state.dailySolved) {
                            stringResource(R.string.home_daily_done)
                        } else {
                            state.dailyPicture?.let { stringResource(R.string.home_numbers, it.puzzle.numbers.count) }.orEmpty()
                        },
                        picture = state.dailyPicture,
                        onClick = { actions.play(daily) },
                        modifier = card,
                    )
                }
            }
        }
        item { SectionHeading(stringResource(R.string.home_library), Modifier.width720()) }
        items(PuzzleGenerator.SIZES.toList()) { size ->
            ContentsRow(
                title = sizeLabel(size),
                modifier = Modifier.width720(),
                detail = (state.solvedPerSize[size] ?: 0).takeIf { it > 0 }?.let { stringResource(R.string.home_solved_count, it) },
                onClick = { actions.library(size) },
            ) { Icon(PageIcons.Forward, contentDescription = null, Modifier.size(24.dp)) }
        }
        val more = state.started.drop(1)
        if (more.isNotEmpty()) {
            item { SectionHeading(stringResource(R.string.home_also_started), Modifier.width720()) }
            items(more, key = { it.id.key }) { puzzle ->
                ContentsRow(
                    title = puzzleLabel(puzzle.id),
                    modifier = Modifier.width720(),
                    detail = packLabel(puzzle.id.size, puzzle.id.level) + "\n" + stringResource(R.string.home_percent, puzzle.percent),
                    onClick = { actions.play(puzzle.id) },
                )
            }
        }
        item {
            Column(Modifier.width720().padding(top = 28.dp)) {
                HorizontalDivider(color = Page.colors.ink)
                ContentsRow(stringResource(R.string.calendar), icon = PageIcons.Calendar, onClick = actions::calendar)
                ContentsRow(stringResource(R.string.statistics), icon = PageIcons.Statistics, onClick = actions::statistics)
                ContentsRow(stringResource(R.string.how_to_play), icon = PageIcons.Help, onClick = actions::howTo)
                ContentsRow(stringResource(R.string.settings), icon = PageIcons.Settings, onClick = actions::settings)
            }
        }
    }
}

/** Keeps lines readable on wide screens. */
private fun Modifier.width720() = widthIn(max = 720.dp).fillMaxWidth()

/** Title of the "magazine" between double rules, with the date below. */
@Composable
private fun Masthead(today: LocalDate, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalDivider(color = Page.colors.ink, thickness = 2.5.dp)
        HorizontalDivider(Modifier.padding(top = 3.dp), color = Page.colors.ink)
        HeadingText(stringResource(R.string.app_name), MaterialTheme.typography.headlineLarge, Modifier.padding(vertical = 10.dp), TextAlign.Center)
        HorizontalDivider(color = Page.colors.rule)
        Text(
            formatDate(today, java.time.format.FormatStyle.FULL),
            style = MaterialTheme.typography.bodyMedium,
            color = Page.colors.softInk,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 6.dp),
        )
        HorizontalDivider(color = Page.colors.rule)
    }
}

@Composable
private fun PictureCard(title: String, line: String, detail: String, picture: Board?, onClick: () -> Unit, modifier: Modifier) {
    PaperCard(onClick, modifier) {
        val words: @Composable () -> Unit = {
            Text(title, style = MaterialTheme.typography.titleLarge, color = Page.colors.accent)
            Text(line, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodyMedium, color = Page.colors.softInk)
        }
        if (LocalDensity.current.fontScale >= LARGE_TEXT) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { words() }
        } else {
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                if (picture != null) PatternThumbnail(picture, Modifier.size(84.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) { words() }
            }
        }
    }
}

object HomeSamples {
    fun state(): HomeState {
        val open = PlaySamples.middle(13, Level.HARD)
        fun started(size: Int, level: Level, number: Int, percent: Int) =
            PuzzleSummary(PuzzleId.Pack(size, level, number), percent, finished = false, everSolved = false, null, removed = false, started = true)
        return HomeState(
            today = LocalDate.of(2027, 3, 18),
            started = listOf(started(13, Level.HARD, 12, 48), started(9, Level.EASY, 31, 12)),
            continuePicture = open.board,
            dailyPicture = PlaySamples.middle(13, Level.MEDIUM, 0f).board,
            solvedPerSize = mapOf(9 to 14, 11 to 6, 13 to 21),
            loaded = true,
        )
    }
}

@Preview(widthDp = 360, heightDp = 900)
@Composable
private fun HomePreview() {
    FillInTheme { HomeScreen(remember { HomeSamples.state() }, HomeActions.None) }
}
