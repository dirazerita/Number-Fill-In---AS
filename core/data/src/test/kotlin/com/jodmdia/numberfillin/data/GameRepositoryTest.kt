package com.jodmdia.numberfillin.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.Move
import com.jodmdia.numberfillin.engine.PuzzleId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GameRepositoryTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val day = LocalDate.of(2027, 1, 6)
    private val clock = Clock.fixed(Instant.parse("2027-01-06T12:00:00Z"), ZoneOffset.UTC)
    private lateinit var database: PuzzleDatabase

    @Before
    fun clean() {
        context.deleteDatabase(NAME)
        database = openDatabase()
    }

    @After
    fun close() = database.close()

    private fun openDatabase() = Room.databaseBuilder(context, PuzzleDatabase::class.java, NAME).build()

    private fun repository(): GameRepository {
        val dao = database.puzzles()
        return GameRepository(dao, PuzzleSource(context, dao, Dispatchers.Default), clock, CoroutineScope(Job() + Dispatchers.Default))
    }

    /** What the system does when it kills the app: nothing is closed or flushed, a new process opens the file. */
    private fun killAndReopen(): GameRepository {
        database.close()
        database = openDatabase()
        return repository()
    }

    private suspend fun GameRepository.playAll(id: PuzzleId, count: Int = Int.MAX_VALUE): Game {
        var game = open(id)
        for (slot in game.session.puzzle.pattern.slots) {
            if (game.session.cursor >= count) break
            val move: Move = game.session.board.place(slot, game.session.puzzle.numberInSlot[slot.index], false) ?: continue
            game = game.copy(session = game.session.play(move), elapsedMillis = game.elapsedMillis + 1_000)
            saveMove(game, move).join()
        }
        return game
    }

    @Test
    fun `quick moves are stored in the order they were made`() = runBlocking {
        repeat(10) { round ->
            val id = PuzzleId.Pack(9, Level.EASY, round + 1)
            val games = repository()
            var game = games.open(id)
            val slots = game.session.puzzle.pattern.slots
            for (slot in slots.take(12)) {
                val move = game.session.board.place(slot, game.session.puzzle.numberInSlot[slot.index], false) ?: continue
                game = game.copy(session = game.session.play(move))
                games.saveMove(game, move)
            }
            game = game.copy(session = game.session.undo())
            games.saveState(game)
            games.finishWrites()
            val after = killAndReopen().open(id)
            assertEquals(game.session.cursor, after.session.cursor)
            assertEquals(game.session.board.entries, after.session.board.entries)
        }
    }

    @Test
    fun `no move is lost when the app is killed after any move`() = runBlocking {
        val id = PuzzleId.Pack(9, Level.MEDIUM, 3)
        var repository = repository()
        var game = repository.open(id)
        for (slot in game.session.puzzle.pattern.slots) {
            val move = game.session.board.place(slot, game.session.puzzle.numberInSlot[slot.index], slot.index % 3 == 0) ?: continue
            game = game.copy(session = game.session.play(move), elapsedMillis = game.elapsedMillis + 1_000)
            repository.saveMove(game, move).join()
            repository = killAndReopen()
            val restored = repository.open(id)
            assertEquals(game.session.board.entries, restored.session.board.entries)
            assertEquals(game.session.cursor, restored.session.cursor)
            assertEquals(game.elapsedMillis, restored.elapsedMillis)
            assertEquals(game.session.undo().board.entries, restored.session.undo().board.entries)
            game = restored
        }
        assertTrue(game.session.board.isSolved)
    }

    @Test
    fun `undo position survives`() = runBlocking {
        val id = PuzzleId.Pack(11, Level.EASY, 1)
        val repository = repository()
        var game = repository.playAll(id, count = 5)
        game = game.copy(session = game.session.undo().undo())
        repository.saveState(game).join()
        val restored = killAndReopen().open(id)
        assertEquals(3, restored.session.cursor)
        assertTrue(restored.session.canRedo)
        assertEquals(game.session.redo().board.entries, restored.session.redo().board.entries)
    }

    @Test
    fun `a solve is counted and keeps the best time after a reset`() = runBlocking {
        val id = PuzzleId.Pack(9, Level.EASY, 1)
        val repository = repository()
        val game = repository.playAll(id)
        assertTrue(game.session.board.isSolved)
        var summary = repository.pack(9, Level.EASY).first().first()
        assertTrue(summary.finished)
        assertEquals(game.elapsedMillis, summary.bestMillis)
        assertEquals(1, repository.statistics().first().solved)

        repository.reset(id).join()
        summary = repository.pack(9, Level.EASY).first().first()
        assertFalse(summary.finished)
        assertTrue(summary.everSolved)
        assertEquals(game.elapsedMillis, summary.bestMillis)
        assertEquals(0, repository.open(id).session.cursor)
    }

    @Test
    fun `a removed puzzle leaves the lists and can come back`() = runBlocking {
        val id = PuzzleId.Pack(9, Level.EASY, 2)
        val repository = repository()
        repository.playAll(id, count = 2)
        assertEquals(listOf<PuzzleId>(id), repository.started().first().map { it.id })
        repository.remove(id).join()
        assertTrue(repository.started().first().isEmpty())
        assertTrue(repository.pack(9, Level.EASY).first()[1].removed)
        assertEquals(PuzzleId.Pack(9, Level.EASY, 3), repository.nextAfter(PuzzleId.Pack(9, Level.EASY, 1)))
        repository.bringBackRemoved(9, Level.EASY).join()
        assertFalse(repository.pack(9, Level.EASY).first()[1].removed)
    }

    @Test
    fun `new puzzles are made before a pack runs out`() = runBlocking {
        val repository = repository()
        val source = PuzzleSource(context, database.puzzles(), Dispatchers.Default)
        val shipped = source.count(9, Level.MEDIUM).first()
        source.keepAhead(9, Level.MEDIUM, 1)
        assertEquals(shipped, source.count(9, Level.MEDIUM).first())
        source.keepAhead(9, Level.MEDIUM, shipped - 3)
        assertEquals(shipped + PuzzleSource.BATCH, source.count(9, Level.MEDIUM).first())
        val made = source.puzzle(PuzzleId.Pack(9, Level.MEDIUM, shipped + 1))
        assertNotEquals(made.solution.toList(), source.puzzle(PuzzleId.Pack(9, Level.MEDIUM, shipped + 2)).solution.toList())
        assertEquals(shipped + PuzzleSource.BATCH, repository.pack(9, Level.MEDIUM).first().size)
    }

    @Test
    fun `only dailies solved on their own day count for the streak`() = runBlocking {
        val repository = repository()
        repository.playAll(PuzzleId.Daily(day))
        repository.playAll(PuzzleId.Daily(day.minusDays(1)))
        val month = repository.month(day).first()
        assertEquals(setOf(day), month.onTime)
        assertEquals(setOf(day.minusDays(1)), month.late)
        assertEquals(1, repository.statistics().first().currentStreak)
    }

    @Test
    fun `an unknown puzzle has no progress`() = runBlocking {
        assertNull(database.puzzles().progress("13-E-9"))
    }

    private companion object {
        const val NAME = "test.db"
    }
}
