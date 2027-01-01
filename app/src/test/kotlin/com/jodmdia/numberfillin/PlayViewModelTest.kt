package com.jodmdia.numberfillin

import android.app.Activity
import android.content.Context
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.SavedStateHandle
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jodmdia.numberfillin.ads.AdsManager
import com.jodmdia.numberfillin.ads.NoOpAdsManager
import com.jodmdia.numberfillin.ads.RewardOutcome
import com.jodmdia.numberfillin.analytics.NoOpAnalytics
import com.jodmdia.numberfillin.common.RecentErrors
import com.jodmdia.numberfillin.common.SessionStats
import com.jodmdia.numberfillin.common.Sounds
import com.jodmdia.numberfillin.data.GameRepository
import com.jodmdia.numberfillin.data.PuzzleDatabase
import com.jodmdia.numberfillin.data.PuzzleSource
import com.jodmdia.numberfillin.data.SettingsRepository
import com.jodmdia.numberfillin.engine.Hint
import com.jodmdia.numberfillin.play.HintPanel
import com.jodmdia.numberfillin.play.OfferMessage
import com.jodmdia.numberfillin.play.PlayEvent
import com.jodmdia.numberfillin.play.PlayState
import com.jodmdia.numberfillin.play.PlayViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Clock

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class PlayViewModelTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val clock = Clock.systemDefaultZone()
    private lateinit var database: PuzzleDatabase
    private lateinit var scope: CoroutineScope
    private val files = ArrayList<File>()
    private val main = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(main)
        context.deleteDatabase(NAME)
        open()
    }

    private fun open() {
        scope = CoroutineScope(Job() + Dispatchers.Default)
        database = Room.databaseBuilder(context, PuzzleDatabase::class.java, NAME).build()
    }

    @After
    fun tearDown() {
        database.close()
        scope.cancel()
        Dispatchers.resetMain()
    }

    private fun viewModel(puzzle: String = "9-E-1", ads: AdsManager = NoOpAdsManager()): PlayViewModel {
        val dao = database.puzzles()
        val games = GameRepository(dao, PuzzleSource(context, dao, Dispatchers.Default), clock, scope)
        val file = File.createTempFile("settings", ".preferences_pb").also { it.delete(); files += it }
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(scope = scope) { file })
        return PlayViewModel(
            SavedStateHandle(mapOf("puzzle" to puzzle)), games, settings, ads, NoOpAnalytics, Sounds(context),
            SessionStats(games), RecentErrors(clock), Dispatchers.Default,
        )
    }

    private suspend fun PlayViewModel.ready(condition: (PlayState) -> Boolean = { true }): PlayState =
        withTimeout(10_000) { state.first { it != null && condition(it) }!! }

    private fun PlayViewModel.fill(slot: Int) {
        val current = state.value!!
        val target = current.puzzle.pattern.slots[slot]
        if (current.board.reading[slot] >= 0) return
        var now = state.value!!
        // Tap the first cell, and once more if that chose the other direction.
        tapCell(target.cells[0])
        now = state.value!!
        if (now.selectedSlot != slot) tapCell(target.cells[0])
        now = state.value!!
        assertEquals(slot, now.selectedSlot)
        tapNumber(now.puzzle.numberInSlot[slot])
    }

    @Test
    fun `a puzzle can be solved by tapping`() = runBlocking {
        val model = viewModel()
        val first = model.ready()
        for (slot in first.puzzle.pattern.slots) model.fill(slot.index)
        assertTrue(model.state.value!!.solved)
        val solved = async { model.events.filterIsInstance<PlayEvent.Solved>().first() }
        val event = withTimeout(10_000) {
            // The screen shows the finished grid for a moment. That pause runs on the test clock.
            while (!solved.isCompleted) {
                main.scheduler.advanceTimeBy(1_000)
                delay(10)
            }
            solved.await()
        }
        assertEquals("9-E-1", event.result.puzzle)
    }

    @Test
    fun `a new process finds the puzzle as it was`() = runBlocking {
        val model = viewModel()
        model.ready()
        for (slot in 0..6) model.fill(slot)
        model.undo()
        val before = model.state.value!!
        // Wait for the last write only, then throw the process away.
        withTimeout(10_000) { while (database.puzzles().progress("9-E-1")?.cursor != before.session.cursor) delay(10) }
        scope.cancel()
        database.close()
        open()
        val after = viewModel().ready()
        assertEquals(before.board.entries, after.board.entries)
        assertEquals(before.session.cursor, after.session.cursor)
        assertTrue(after.session.canRedo)
    }

    @Test
    fun `three free hints, then an offer`() = runBlocking {
        val model = viewModel()
        model.ready()
        for (left in 2 downTo 0) {
            model.askHint()
            val state = model.ready { it.panel is HintPanel.Explain }
            assertTrue((state.panel as HintPanel.Explain).hint is Hint.Next)
            assertEquals(left, state.hintsLeft)
            model.placeHint()
            assertEquals(null, model.state.value!!.panel)
        }
        model.askHint()
        assertEquals(HintPanel.Offer(), model.ready { it.panel != null }.panel)
        model.watchAd(Robolectric.buildActivity(Activity::class.java).get())
        assertEquals(OfferMessage.NO_AD, (model.ready { (it.panel as? HintPanel.Offer)?.message != null }.panel as HintPanel.Offer).message)
    }

    @Test
    fun `only an earned reward adds hints`() = runBlocking {
        for ((outcome, expected) in listOf(RewardOutcome.EARNED to 3 + 3, RewardOutcome.GIFT to 3 + 3, RewardOutcome.NOT_EARNED to 3)) {
            val ads = object : AdsManager by NoOpAdsManager() {
                override suspend fun showForHints(activity: Activity) = outcome
            }
            val model = viewModel("9-E-${outcome.ordinal + 20}", ads)
            model.ready()
            model.watchAd(Robolectric.buildActivity(Activity::class.java).get())
            assertEquals("$outcome", expected, model.state.value!!.hintsLeft)
        }
    }

    @Test
    fun `a mistake costs no hint`() = runBlocking {
        val model = viewModel()
        val state = model.ready()
        val slot = state.puzzle.pattern.slots[0]
        model.tapCell(slot.cells[0])
        model.tapNumber(state.puzzle.numbers.byLength[slot.length].first { it != state.puzzle.numberInSlot[0] })
        model.askHint()
        val after = model.ready { it.panel != null }
        assertTrue((after.panel as HintPanel.Explain).hint is Hint.Mistake)
        assertEquals(3, after.hintsLeft)
    }

    private companion object {
        const val NAME = "play-test.db"
    }
}
