package com.jodmdia.numberfillin.data

import android.content.Context
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.Puzzle
import com.jodmdia.numberfillin.engine.PuzzleGenerator
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.engine.PuzzlePack
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Finds a puzzle by its id: in the shipped pack, among the ones made here, or by making it now. */
@Singleton
class PuzzleSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val dao: PuzzleDao,
    @param:ComputeDispatcher private val compute: CoroutineDispatcher,
) {
    private val openLock = Mutex()
    private val makeLock = Mutex()
    private var archive: PuzzlePack.Archive? = null

    private suspend fun archive(): PuzzlePack.Archive = openLock.withLock {
        archive ?: withContext(compute) {
            PuzzlePack.read(context.assets.open("puzzles.bin").use { it.readBytes() })
        }.also { archive = it }
    }

    suspend fun puzzle(id: PuzzleId): Puzzle = withContext(compute) {
        when (id) {
            is PuzzleId.Daily -> PuzzleGenerator.generate(id.size, id.level, id.seed)
            is PuzzleId.Pack -> archive().puzzle(id.size, id.level, id.number)
                ?: dao.madePuzzle(id.size, id.level.name, id.number)?.let { PuzzlePack.decode(id.size, it.data) }
                ?: PuzzleGenerator.generate(id.size, id.level, id.seed)
        }
    }

    /** Puzzles that can be opened right now: shipped plus made. */
    fun count(size: Int, level: Level): Flow<Int> = flow {
        val shipped = archive().count(size, level)
        emitAll(dao.madeCount(size, level.name).map { shipped + it })
    }

    /** Makes more puzzles when the player gets close to the end of a pack. [reached] is the highest opened number. */
    suspend fun keepAhead(size: Int, level: Level, reached: Int) {
        makeLock.withLock {
            val available = count(size, level).first()
            if (available - reached >= LOW_WATER) return
            withContext(compute) {
                for (number in available + 1..available + BATCH) {
                    val id = PuzzleId.Pack(size, level, number)
                    val puzzle = PuzzleGenerator.generate(size, level, id.seed)
                    dao.insertMade(MadePuzzleEntity(size, level.name, number, PuzzlePack.encode(puzzle)))
                }
            }
        }
    }

    companion object {
        const val LOW_WATER = 10
        const val BATCH = 20
    }
}
