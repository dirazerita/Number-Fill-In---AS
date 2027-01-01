package com.jodmdia.numberfillin.play

import android.app.Activity
import android.os.SystemClock
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jodmdia.numberfillin.PlayRoute
import com.jodmdia.numberfillin.ResultRoute
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.ads.RewardOutcome
import com.jodmdia.numberfillin.analytics.Analytics
import com.jodmdia.numberfillin.common.RecentErrors
import com.jodmdia.numberfillin.common.SessionStats
import com.jodmdia.numberfillin.common.Sounds
import com.jodmdia.numberfillin.data.ComputeDispatcher
import com.jodmdia.numberfillin.data.Game
import com.jodmdia.numberfillin.data.GameRepository
import com.jodmdia.numberfillin.data.Settings
import com.jodmdia.numberfillin.data.SettingsRepository
import com.jodmdia.numberfillin.engine.Hint
import com.jodmdia.numberfillin.engine.HintFinder
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleId
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** Things that happen once. */
sealed interface PlayEvent {
    data class Show(val note: Note) : PlayEvent
    data class Solved(val result: ResultRoute) : PlayEvent
    data object Tap : PlayEvent
}

@HiltViewModel
class PlayViewModel @Inject constructor(
    handle: SavedStateHandle,
    private val games: GameRepository,
    settingsRepository: SettingsRepository,
    private val ads: AdsManager,
    private val analytics: Analytics,
    private val sounds: Sounds,
    private val stats: SessionStats,
    private val errors: RecentErrors,
    @param:ComputeDispatcher private val compute: CoroutineDispatcher,
) : ViewModel(), PlayActions {

    private val id: PuzzleId = PuzzleId.parse(handle.toRoute<PlayRoute>().puzzle) ?: PuzzleId.Pack(9, Level.EASY, 1)

    private val mutableState = MutableStateFlow<PlayState?>(null)
    val state: StateFlow<PlayState?> = mutableState.asStateFlow()

    val settings: StateFlow<Settings> = settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, Settings())

    private val eventChannel = Channel<PlayEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    /** Stored facts that do not show on the screen. Grid and time come from [state]. */
    private var game: Game? = null
    private var ticker: Job? = null

    init {
        viewModelScope.launch {
            val opened = games.open(id)
            game = opened
            mutableState.value = PlayState(
                id = id,
                session = opened.session,
                elapsedMillis = opened.elapsedMillis,
                hintsLeft = opened.hintsLeft(),
            )
            ads.userActed()
            if (resumed) startClock()
        }
    }

    private fun Game.hintsLeft() = (PlayState.FREE_HINTS + hintsGranted - hintsUsed).coerceAtLeast(0)

    // ---- Time. Counts only while the screen is in front. ----

    private var resumed = false

    fun onResume() {
        resumed = true
        startClock()
    }

    fun onPause() {
        resumed = false
        ticker?.cancel()
        ticker = null
        val current = mutableState.value ?: return
        ads.setTaskRunning(false)
        if (!current.solved && current.session.cursor > 0) games.saveTime(id, current.elapsedMillis)
    }

    private fun startClock() {
        val current = mutableState.value ?: return
        ads.setTaskRunning(!current.solved)
        if (current.solved || ticker?.isActive == true) return
        ticker = viewModelScope.launch {
            var last = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(1_000)
                val now = SystemClock.elapsedRealtime()
                val step = now - last
                last = now
                mutableState.value = mutableState.value?.let { it.copy(elapsedMillis = it.elapsedMillis + step) }
            }
        }
    }

    // ---- Moves ----

    private fun handle(result: TapResult) {
        val current = mutableState.value ?: return
        when (result) {
            is TapResult.Select -> mutableState.value = result.state
            is TapResult.Refuse -> show(result.note)
            TapResult.Nothing -> Unit
            is TapResult.Play -> {
                if (current.solved) return show(Note.AlreadySolved)
                val next = PlayLogic.apply(result, current.session).copy(elapsedMillis = current.elapsedMillis)
                mutableState.value = next
                // Written at once and outside this screen's life, so a killed app loses no move.
                val saved = store(next) ?: return
                games.saveMove(saved, result.move)
                feedback()
                ads.userActed()
                if (next.solved) finish(saved)
            }
        }
    }

    private fun store(state: PlayState): Game? =
        game?.copy(session = state.session, elapsedMillis = state.elapsedMillis)?.also { game = it }

    private fun finish(solvedGame: Game) {
        ticker?.cancel()
        ticker = null
        ads.setTaskRunning(false)
        ads.puzzleSolved()
        val newBest = solvedGame.bestMillis == null || solvedGame.elapsedMillis < solvedGame.bestMillis!!
        val best = minOf(solvedGame.bestMillis ?: Long.MAX_VALUE, solvedGame.elapsedMillis)
        viewModelScope.launch {
            if (stats.solved()) analytics.firstCoreAction()
            analytics.coreActionDone(id.size, id.level.name.lowercase(), id is PuzzleId.Daily)
            if (settings.value.sound) sounds.solved()
            // A moment to look at the finished grid.
            delay(FINISHED_GRID_MILLIS)
            eventChannel.send(
                PlayEvent.Solved(ResultRoute(id.key, solvedGame.elapsedMillis, best, newBest && solvedGame.bestMillis != null, solvedGame.hintsUsed)),
            )
        }
    }

    private fun feedback() {
        if (settings.value.sound) {
            sounds.prepare()
            sounds.tap()
        }
        eventChannel.trySend(PlayEvent.Tap)
    }

    private fun show(note: Note) {
        eventChannel.trySend(PlayEvent.Show(note))
    }

    private inline fun withState(action: (PlayState) -> TapResult) {
        mutableState.value?.let { handle(action(it)) }
    }

    override fun tapCell(cell: Int) = withState { PlayLogic.tapCell(it, cell) }
    override fun tapNumber(number: Int) = withState { PlayLogic.tapNumber(it, number) }
    override fun dropNumber(number: Int, cell: Int) = withState { PlayLogic.dropNumber(it, number, cell) }
    override fun typeDigit(digit: Int) = withState { PlayLogic.typeDigit(it, digit) }
    override fun erase() = withState { PlayLogic.erase(it) }

    override fun finishPencil(keep: Boolean) = withState { state ->
        state.board.finishPencil(keep)?.let { TapResult.Play(it, state) } ?: TapResult.Nothing
    }

    override fun undo() = step { it.copy(session = it.session.undo()) }
    override fun redo() = step { it.copy(session = it.session.redo()) }

    private fun step(change: (PlayState) -> PlayState) {
        val current = mutableState.value ?: return
        if (current.solved) return show(Note.AlreadySolved)
        val next = change(current).copy(mistakes = emptySet())
        if (next.session === current.session) return
        mutableState.value = next
        store(next)?.let { games.saveState(it) }
    }

    override fun togglePencil() {
        mutableState.value = mutableState.value?.let { it.copy(pencil = !it.pencil) }
    }

    override fun toggleKeypad() {
        mutableState.value = mutableState.value?.let {
            val open = !it.keypad
            // The keypad needs a cell to write in.
            val cell = it.cursor ?: if (open) it.puzzle.pattern.slots[0].start else null
            it.copy(keypad = open, cursor = cell, selectedSlot = it.selectedSlot ?: if (open) 0 else null, selectedNumber = null)
        }
    }

    override fun check() {
        val current = mutableState.value ?: return
        val printed = (0 until current.puzzle.pattern.cellCount).count { current.puzzle.isPrinted(it) }
        if (current.board.filledCells == printed) return show(Note.NothingToCheck)
        val wrong = current.board.wrongCells()
        mutableState.value = current.copy(mistakes = wrong)
        show(if (wrong.isEmpty()) Note.GridIsRight else Note.GridIsWrong(wrong.size))
    }

    // ---- Hints ----

    override fun askHint() {
        val current = mutableState.value ?: return
        if (current.solved) return show(Note.AlreadySolved)
        viewModelScope.launch {
            val hint = withContext(compute) { HintFinder.find(current.board) } ?: return@launch
            val now = mutableState.value ?: return@launch
            if (now.session !== current.session) return@launch
            if (hint is Hint.Mistake) {
                mutableState.value = now.copy(panel = HintPanel.Explain(hint), mistakes = hint.cells)
                return@launch
            }
            if (now.hintsLeft == 0) {
                mutableState.value = now.copy(panel = HintPanel.Offer())
                return@launch
            }
            hint as Hint.Next
            val saved = game?.let { it.copy(hintsUsed = it.hintsUsed + 1, session = now.session, elapsedMillis = now.elapsedMillis) } ?: return@launch
            game = saved
            games.saveState(saved)
            ads.userActed()
            mutableState.value = now.copy(
                panel = HintPanel.Explain(hint),
                hintsLeft = saved.hintsLeft(),
                selectedSlot = hint.slot,
                cursor = null,
                selectedNumber = null,
            )
        }
    }

    override fun placeHint() {
        val current = mutableState.value ?: return
        val hint = (current.panel as? HintPanel.Explain)?.hint as? Hint.Next ?: return
        val slot = current.puzzle.pattern.slots[hint.slot]
        val move = current.board.place(slot, hint.number, pencil = false)
        val closed = current.copy(panel = null, selectedSlot = null, cursor = null)
        handle(if (move == null) TapResult.Select(closed) else TapResult.Play(move, closed))
    }

    override fun closePanel() {
        mutableState.value = mutableState.value?.copy(panel = null)
    }

    /** The player chose to watch an ad for three more hints. */
    fun watchAd(activity: Activity) {
        val current = mutableState.value ?: return
        if ((current.panel as? HintPanel.Offer)?.waiting == true) return
        mutableState.value = current.copy(panel = HintPanel.Offer(waiting = true))
        viewModelScope.launch {
            when (ads.showForHints(activity)) {
                RewardOutcome.EARNED, RewardOutcome.GIFT -> {
                    val saved = game?.let { it.copy(hintsGranted = it.hintsGranted + PlayState.HINTS_PER_AD) } ?: return@launch
                    game = saved
                    games.saveState(saved)
                    mutableState.value = mutableState.value?.copy(panel = null, hintsLeft = saved.hintsLeft())
                    show(Note.HintsAdded)
                }
                RewardOutcome.NOT_EARNED -> offerAgain(OfferMessage.CLOSED_EARLY)
                RewardOutcome.UNAVAILABLE -> {
                    errors.note()
                    offerAgain(OfferMessage.NO_AD)
                }
            }
        }
    }

    private fun offerAgain(message: OfferMessage) {
        mutableState.value = mutableState.value?.copy(panel = HintPanel.Offer(message))
    }

    override fun reset() {
        val current = game ?: return
        viewModelScope.launch {
            games.reset(id).join()
            val fresh = games.open(id)
            game = fresh.copy(bestMillis = fresh.bestMillis ?: current.bestMillis)
            mutableState.value = PlayState(id, fresh.session, hintsLeft = fresh.hintsLeft())
            if (resumed) startClock()
        }
    }

    override fun onCleared() {
        ads.setTaskRunning(false)
    }

    private companion object {
        const val FINISHED_GRID_MILLIS = 900L
    }
}
