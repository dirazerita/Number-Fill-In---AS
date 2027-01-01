package com.jodmdia.numberfillin.result

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.ResultRoute
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.common.formatTime
import com.jodmdia.numberfillin.common.packLabel
import com.jodmdia.numberfillin.common.puzzleLabel
import com.jodmdia.numberfillin.data.GameRepository
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.review.ReviewPrompter
import com.jodmdia.numberfillin.ui.FillInTheme
import com.jodmdia.numberfillin.ui.InkButton
import com.jodmdia.numberfillin.ui.LARGE_TEXT
import com.jodmdia.numberfillin.ui.Page
import com.jodmdia.numberfillin.ui.PageIcons
import com.jodmdia.numberfillin.ui.PaperButton
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ResultViewModel @Inject constructor(
    private val games: GameRepository,
    val ads: AdsManager,
    val review: ReviewPrompter,
) : ViewModel() {
    val streak = games.statistics().map { it.currentStreak }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    suspend fun next(id: PuzzleId): PuzzleId = games.nextAfter(id)
}

@Composable
fun ResultRouteScreen(
    result: ResultRoute,
    onNext: (PuzzleId) -> Unit,
    onPrint: (PuzzleId) -> Unit,
    onHome: () -> Unit,
    viewModel: ResultViewModel = hiltViewModel(),
) {
    val id = remember(result) { PuzzleId.parse(result.puzzle) } ?: return
    val streak by viewModel.streak.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val scope = rememberCoroutineScope()
    var leaving by remember { mutableStateOf(false) }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!asked && activity != null) {
            asked = true
            viewModel.review.maybeAsk(activity)
        }
    }
    ResultScreen(
        id = id,
        result = result,
        streak = streak,
        onNext = {
            if (!leaving) {
                leaving = true
                scope.launch {
                    val next = viewModel.next(id)
                    if (activity != null) viewModel.ads.showAfterResult(activity, result.elapsedMillis)
                    onNext(next)
                }
            }
        },
        onPrint = { onPrint(id) },
        onHome = onHome,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResultScreen(
    id: PuzzleId,
    result: ResultRoute,
    streak: Int,
    onNext: () -> Unit,
    onPrint: () -> Unit,
    onHome: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Page.colors.paper)
            .verticalScroll(rememberScrollState())
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout)),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            androidx.compose.material3.Icon(PageIcons.Check, contentDescription = null, Modifier.size(56.dp), tint = Page.colors.accent)
            Text(
                stringResource(R.string.result_title),
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                puzzleLabel(id) + "\n" + packLabel(id.size, id.level),
                style = MaterialTheme.typography.bodyLarge,
                color = Page.colors.softInk,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
            )
            Text(stringResource(R.string.result_text), style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
            HorizontalDivider(Modifier.padding(top = 20.dp), color = Page.colors.ink)
            Fact(stringResource(R.string.result_time), formatTime(result.elapsedMillis))
            Fact(stringResource(R.string.result_best), formatTime(result.bestMillis))
            Fact(stringResource(R.string.result_hints), result.hintsUsed.toString())
            if (id is PuzzleId.Daily) Fact(stringResource(R.string.streak_current), streak.toString())
            if (result.newBest) {
                Text(
                    stringResource(R.string.result_new_best),
                    style = MaterialTheme.typography.titleMedium,
                    color = Page.colors.accent,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            InkButton(stringResource(R.string.next_puzzle), onNext, Modifier.fillMaxWidth().padding(top = 28.dp))
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // One below the other when the text is very large: half a row would split the words.
                val share = if (LocalDensity.current.fontScale >= LARGE_TEXT) Modifier.fillMaxWidth() else Modifier.weight(1f)
                PaperButton(stringResource(R.string.print_puzzle), onPrint, share, PageIcons.Print)
                PaperButton(stringResource(R.string.to_home), onHome, share)
            }
        }
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Column {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f).padding(end = 12.dp))
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
        HorizontalDivider(color = Page.colors.rule)
    }
}

@Preview(widthDp = 360, heightDp = 740)
@Composable
private fun ResultPreview() {
    FillInTheme {
        ResultScreen(PuzzleId.Pack(13, Level.HARD, 12), ResultRoute("13-H-12", 754_000, 701_000, false, 1), 4, {}, {}, {})
    }
}
