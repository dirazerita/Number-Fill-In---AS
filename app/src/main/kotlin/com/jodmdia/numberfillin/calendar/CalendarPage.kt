package com.jodmdia.numberfillin.calendar

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.common.PageColumn
import com.jodmdia.numberfillin.common.currentLocale
import com.jodmdia.numberfillin.common.formatDate
import com.jodmdia.numberfillin.data.DailyMonth
import com.jodmdia.numberfillin.data.GameRepository
import com.jodmdia.numberfillin.data.Statistics
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.ui.ContentsRow
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.IconAction
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.PageIcons
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import javax.inject.Inject

data class CalendarState(
    val today: LocalDate,
    val month: YearMonth,
    val days: DailyMonth = DailyMonth(emptySet(), emptySet(), emptySet()),
    val statistics: Statistics = Statistics(),
) {
    val canGoBack get() = month > FIRST_MONTH
    val canGoForward get() = month < YearMonth.from(today)

    companion object {
        /** The daily puzzle starts here. */
        val FIRST_MONTH: YearMonth = YearMonth.of(2027, 1)
    }
}

@HiltViewModel
@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModel @Inject constructor(private val handle: SavedStateHandle, private val games: GameRepository) : ViewModel() {
    private val month = handle.getStateFlow(MONTH, YearMonth.from(games.today()).toString()).map(YearMonth::parse)

    val state: StateFlow<CalendarState> = combine(
        month.flatMapLatest { value -> games.month(value.atDay(1)).map { value to it } },
        games.statistics(),
    ) { (month, days), statistics -> CalendarState(games.today(), month, days, statistics) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarState(games.today(), YearMonth.from(games.today())))

    fun turn(months: Long) {
        handle[MONTH] = state.value.month.plusMonths(months).toString()
    }

    private companion object {
        const val MONTH = "month"
    }
}

@Composable
fun CalendarRouteScreen(onBack: () -> Unit, onPlay: (PuzzleId) -> Unit, viewModel: CalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CalendarScreen(state, onBack, viewModel::turn, { onPlay(PuzzleId.Daily(it)) })
}

private enum class DayState(val label: Int) {
    ON_TIME(R.string.day_on_time),
    LATE(R.string.day_late),
    STARTED(R.string.day_started),
    OPEN(R.string.day_open),
    FUTURE(R.string.day_future),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CalendarScreen(state: CalendarState, onBack: () -> Unit, onTurn: (Long) -> Unit, onDay: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    val locale = currentLocale()
    PageColumn(stringResource(R.string.calendar), onBack, modifier, side = 12.dp) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconAction(PageIcons.Backward, stringResource(R.string.previous_month), { onTurn(-1) }, enabled = state.canGoBack)
            Text(
                DateTimeFormatter.ofPattern(android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale).format(state.month),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            IconAction(PageIcons.Forward, stringResource(R.string.next_month), { onTurn(1) }, enabled = state.canGoForward)
        }
        val first = WeekFields.of(locale).firstDayOfWeek
        // Day cells are as wide as a seventh of the page, so their text may not grow without limit.
        val scale = LocalDensity.current.fontScale
        val daySize = (18f * minOf(scale, 1.4f) / scale).sp
        Row(Modifier.fillMaxWidth()) {
            for (i in 0L..6L) {
                val day = first.plus(i)
                Text(
                    day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                    Modifier.weight(1f).padding(vertical = 6.dp).clearAndSetSemantics { },
                    fontSize = daySize,
                    textAlign = TextAlign.Center,
                    color = Page.colors.softInk,
                )
            }
        }
        val lead = (state.month.atDay(1).dayOfWeek.value - first.value + 7) % 7
        val cells = lead + state.month.lengthOfMonth()
        for (week in 0 until (cells + 6) / 7) {
            Row(Modifier.fillMaxWidth()) {
                for (column in 0..6) {
                    val number = week * 7 + column - lead + 1
                    Box(Modifier.weight(1f).aspectRatio(1f).heightIn(min = 44.dp)) {
                        if (number in 1..state.month.lengthOfMonth()) Day(state, state.month.atDay(number), daySize, onDay)
                    }
                }
            }
        }
        FlowRow(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (kind in listOf(DayState.ON_TIME, DayState.LATE, DayState.STARTED)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { DayMark(kind, Modifier.matchParentSize()) }
                    Text(stringResource(kind.label), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Column(Modifier.padding(top = 18.dp)) {
            ContentsRow(stringResource(R.string.streak_current)) { Text(state.statistics.currentStreak.toString(), style = MaterialTheme.typography.titleLarge) }
            ContentsRow(stringResource(R.string.streak_best)) { Text(state.statistics.bestStreak.toString(), style = MaterialTheme.typography.titleLarge) }
            Text(
                stringResource(R.string.streak_note),
                style = MaterialTheme.typography.bodyMedium,
                color = Page.colors.softInk,
                modifier = Modifier.padding(vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun Day(state: CalendarState, date: LocalDate, size: androidx.compose.ui.unit.TextUnit, onDay: (LocalDate) -> Unit) {
    val kind = when {
        date > state.today -> DayState.FUTURE
        date in state.days.onTime -> DayState.ON_TIME
        date in state.days.late -> DayState.LATE
        date in state.days.started -> DayState.STARTED
        else -> DayState.OPEN
    }
    val spoken = formatDate(date) + ", " + stringResource(kind.label)
    val open = kind != DayState.FUTURE
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .padding(2.dp)
            .then(if (date == state.today) Modifier.border(BorderStroke(2.5.dp, Page.colors.accent)) else Modifier)
            .clickable(enabled = open) { onDay(date) }
            .clearAndSetSemantics {
                contentDescription = spoken
                role = Role.Button
                if (open) onClick { onDay(date); true } else disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        DayMark(kind, Modifier.matchParentSize())
        Text(
            date.dayOfMonth.toString(),
            fontSize = size,
            maxLines = 1,
            fontWeight = if (date == state.today) FontWeight.Bold else FontWeight.Normal,
            color = when (kind) {
                DayState.ON_TIME -> Page.colors.paper
                DayState.FUTURE -> Page.colors.softInk.copy(alpha = 0.55f)
                else -> Page.colors.ink
            },
        )
    }
}

/** Filled square, framed square and dotted corner: three shapes that need no colour. */
@Composable
private fun DayMark(kind: DayState, modifier: Modifier) {
    when (kind) {
        DayState.ON_TIME -> Box(modifier.padding(3.dp).background(Page.colors.ink))
        DayState.LATE -> Box(modifier.padding(3.dp).border(2.dp, Page.colors.ink))
        DayState.STARTED -> Box(modifier.padding(3.dp), contentAlignment = Alignment.BottomEnd) {
            Icon(PageIcons.Pencil, contentDescription = null, Modifier.size(13.dp))
        }
        else -> Unit
    }
}

object CalendarSamples {
    fun state(): CalendarState {
        val today = LocalDate.of(2027, 3, 18)
        return CalendarState(
            today, YearMonth.of(2027, 3),
            DailyMonth(
                onTime = listOf(1, 2, 3, 4, 6, 7, 8, 9, 10, 12, 13, 15, 16, 17).mapTo(HashSet()) { today.withDayOfMonth(it) },
                late = setOf(today.withDayOfMonth(5)),
                started = setOf(today),
            ),
            Statistics(currentStreak = 14, bestStreak = 21),
        )
    }
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun CalendarPreview() {
    FillInTheme { CalendarScreen(CalendarSamples.state(), {}, {}, {}) }
}
