package com.jodmdia.numberfillin.stats

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.common.PageColumn
import com.jodmdia.numberfillin.common.formatTime
import com.jodmdia.numberfillin.common.label
import com.jodmdia.numberfillin.common.sizeLabel
import com.jodmdia.numberfillin.data.BestTime
import com.jodmdia.numberfillin.data.GameRepository
import com.jodmdia.numberfillin.data.Statistics
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.ui.ContentsRow
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.SectionHeading
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class StatisticsViewModel @Inject constructor(games: GameRepository) : ViewModel() {
    val statistics = games.statistics().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

@Composable
fun StatisticsRouteScreen(onBack: () -> Unit, viewModel: StatisticsViewModel = hiltViewModel()) {
    val statistics by viewModel.statistics.collectAsStateWithLifecycle()
    StatisticsScreen(statistics, onBack)
}

/** [statistics] is null while loading. */
@Composable
fun StatisticsScreen(statistics: Statistics?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    PageColumn(stringResource(R.string.statistics), onBack, modifier) {
        if (statistics == null) return@PageColumn
        val minutes = statistics.totalMillis / 60_000
        Value(R.string.stats_solved, statistics.solved.toString())
        Value(R.string.stats_total_time, stringResource(R.string.stats_hours_minutes, (minutes / 60).toInt(), (minutes % 60).toInt()))
        Value(R.string.streak_current, statistics.currentStreak.toString())
        Value(R.string.streak_best, statistics.bestStreak.toString())
        SectionHeading(stringResource(R.string.stats_best_times))
        if (statistics.perPack.isEmpty()) {
            Text(stringResource(R.string.stats_none), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(vertical = 12.dp))
        }
        for (pack in statistics.perPack.sortedWith(compareBy({ it.size }, { Level.valueOf(it.level) }))) {
            ContentsRow(
                title = sizeLabel(pack.size) + "  " + stringResource(Level.valueOf(pack.level).label),
                detail = stringResource(R.string.home_solved_count, pack.solved),
            ) { Text(formatTime(pack.bestMillis), style = MaterialTheme.typography.titleLarge) }
        }
    }
}

@Composable
private fun Value(label: Int, value: String) {
    ContentsRow(stringResource(label)) { Text(value, style = MaterialTheme.typography.titleLarge) }
}

object StatisticsSamples {
    val some = Statistics(
        solved = 41, totalMillis = 34_920_000, currentStreak = 14, bestStreak = 21,
        perPack = listOf(
            BestTime(9, "EASY", 201_000, 14), BestTime(11, "MEDIUM", 512_000, 6),
            BestTime(13, "HARD", 1_204_000, 21), BestTime(17, "EXPERT", 4_021_000, 1),
        ),
    )
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun StatisticsPreview() {
    FillInTheme { StatisticsScreen(StatisticsSamples.some, {}) }
}
