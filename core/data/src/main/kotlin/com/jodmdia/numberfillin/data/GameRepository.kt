package com.jodmdia.numberfillin.data

import com.jodmdia.numberfillin.engine.Board
import com.jodmdia.numberfillin.engine.Entries
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.Move
import com.jodmdia.numberfillin.engine.PlaySession
import com.jodmdia.numberfillin.engine.Puzzle
import com.jodmdia.numberfillin.engine.PuzzleId
import com.jodmdia.numberfillin.engine.Streak
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Clock
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/** An opened puzzle as it was left. */
data class Game(
    val id: PuzzleId,
    val session: PlaySession,
    val elapsedMillis: Long = 0,
    val hintsUsed: Int = 0,
    val hintsGranted: Int = 0,
    val bestMillis: Long? = null,
    val firstSolvedAt: Long? = null,
)

/** Line in a list of puzzles. */
data class PuzzleSummary(
    val id: PuzzleId,
    val percent: Int,
    val finished: Boolean,
    val everSolved: Boolean,
    val bestMillis: Long?,
    val removed: Boolean,
    val started: Boolean,
)

data class Statistics(
    val solved: Int = 0,
    val totalMillis: Long = 0,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val perPack: List<BestTime> = emptyList(),
)

data class DailyMonth(val onTime: Set<LocalDate>, val late: Set<LocalDate>, val started: Set<LocalDate>)

@Singleton
class GameRepository @Inject constructor(
    private val dao: PuzzleDao,
    private val source: PuzzleSource,
    private val clock: Clock,
    @param:AppScope private val scope: CoroutineScope,
) {
    /** Writes run one after the other, in the order of the player's actions, even when the screen is gone. */
    private val writes = Mutex()

    fun today(): LocalDate = LocalDate.now(clock)

    suspend fun open(id: PuzzleId): Game {
        // For example after a quick reopen.
        finishWrites()
        val puzzle = source.puzzle(id)
        val stored = dao.progress(id.key)
        val game = if (stored == null) {
            Game(id, PlaySession.start(puzzle))
        } else {
            val history = dao.moves(id.key).mapNotNull { Move.decode(it.changes) }
            val session = PlaySession.restore(puzzle, history, stored.cursor) ?: PlaySession.start(puzzle)
            Game(id, session, stored.elapsedMillis, stored.hintsUsed, stored.hintsGranted, stored.bestMillis, stored.solvedAt)
        }
        if (id is PuzzleId.Pack) scope.launch { source.keepAhead(id.size, id.level, id.number) }
        return game
    }

    /** Stores the move that led to [game]. Returns at once; the write cannot be cancelled by the screen. */
    fun saveMove(game: Game, move: Move): Job = write {
        val solved = game.session.board.isSolved
        val now = clock.millis()
        dao.saveMove(
            game.toEntity(now, solved),
            MoveEntity(game.id.key, game.session.cursor - 1, move.encode()),
            if (solved) {
                SolveEntity(
                    puzzle = game.id.key,
                    size = game.id.size,
                    level = game.id.level.name,
                    day = game.id.day(),
                    solvedOn = today().toEpochDay(),
                    elapsedMillis = game.elapsedMillis,
                    hintsUsed = game.hintsUsed,
                )
            } else {
                null
            },
        )
    }

    /** Stores undo, redo, hint counts and time. */
    fun saveState(game: Game): Job = write { dao.saveProgress(game.toEntity(clock.millis(), game.session.board.isSolved)) }

    fun saveTime(id: PuzzleId, elapsedMillis: Long): Job = write { dao.saveTime(id.key, elapsedMillis) }

    /** Empties the grid. Best time and statistics stay. */
    fun reset(id: PuzzleId): Job = write { restart(id, removed = false) }

    /** Takes a puzzle out of all lists and forgets its grid. */
    fun remove(id: PuzzleId): Job = write { restart(id, removed = true) }

    fun bringBackRemoved(size: Int, level: Level): Job = write { dao.bringBack(size, level.name) }

    private suspend fun restart(id: PuzzleId, removed: Boolean) {
        val stored = dao.progress(id.key)
        val start = PlaySession.start(source.puzzle(id))
        val fresh = Game(id, start, bestMillis = stored?.bestMillis, firstSolvedAt = stored?.solvedAt)
        dao.restart(fresh.toEntity(clock.millis(), finished = false).copy(removed = removed, filledPercent = 0))
    }

    /** Returns when everything that was handed over so far is stored. */
    suspend fun finishWrites() = writes.withLock { }

    /**
     * Writes one after the other, in the order of the calls. UNDISPATCHED makes each write queue up
     * before this function returns; the lock lets them through in that order.
     */
    private fun write(action: suspend () -> Unit): Job =
        scope.launch(start = CoroutineStart.UNDISPATCHED) { writes.withLock { action() } }

    private fun Game.toEntity(now: Long, finished: Boolean) = ProgressEntity(
        puzzle = id.key,
        size = id.size,
        level = id.level.name,
        day = id.day(),
        cells = session.board.entries.encode(),
        cursor = session.cursor,
        filledPercent = session.board.percent(),
        elapsedMillis = elapsedMillis,
        hintsUsed = hintsUsed,
        hintsGranted = hintsGranted,
        updatedAt = now,
        solvedAt = firstSolvedAt ?: if (finished) now else null,
        bestMillis = if (finished) minOf(bestMillis ?: Long.MAX_VALUE, elapsedMillis) else bestMillis,
        finished = finished,
        removed = false,
    )

    fun started(limit: Int = 20): Flow<List<PuzzleSummary>> = dao.started(limit).map { list -> list.mapNotNull { it.toSummary() } }

    /** Grid of a started puzzle, for the picture on the Continue card. */
    suspend fun preview(id: PuzzleId): Board {
        val puzzle: Puzzle = source.puzzle(id)
        val cells = dao.progress(id.key)?.cells
        return Board(puzzle, cells?.let { Entries.decode(it, puzzle.pattern.cellCount) } ?: Entries.start(puzzle))
    }

    /** All puzzles of a pack in order, including removed ones. */
    fun pack(size: Int, level: Level): Flow<List<PuzzleSummary>> =
        combine(source.count(size, level), dao.packProgress(size, level.name)) { count, progress ->
            val known = progress.mapNotNull { it.toSummary() }.associateBy { (it.id as PuzzleId.Pack).number }
            List(count) { i ->
                known[i + 1] ?: PuzzleSummary(PuzzleId.Pack(size, level, i + 1), 0, finished = false, everSolved = false, null, removed = false, started = false)
            }
        }

    fun solvedPerPack(): Flow<Map<Pair<Int, Level>, Int>> = dao.bestTimes().map { list ->
        list.associate { (it.size to Level.valueOf(it.level)) to it.solved }
    }

    fun statistics(): Flow<Statistics> =
        combine(dao.totals(), dao.bestTimes(), dao.daysSolvedOnTime()) { totals, best, days ->
            val onTime = days.mapTo(HashSet()) { LocalDate.ofEpochDay(it) }
            Statistics(totals.solved, totals.elapsedMillis, Streak.current(onTime, today()), Streak.best(onTime), best)
        }

    fun month(first: LocalDate): Flow<DailyMonth> {
        val from = first.withDayOfMonth(1)
        val to = from.plusMonths(1).minusDays(1)
        return combine(
            dao.daysSolvedOnTime(),
            dao.daysSolved(),
            dao.dailyProgress(from.toEpochDay(), to.toEpochDay()),
        ) { onTime, solved, progress ->
            val good = onTime.mapTo(HashSet()) { LocalDate.ofEpochDay(it) }
            DailyMonth(
                onTime = good,
                late = solved.map { LocalDate.ofEpochDay(it) }.filterTo(HashSet()) { it !in good },
                started = progress.filter { !it.finished && it.cursor > 0 }.mapTo(HashSet()) { LocalDate.ofEpochDay(it.day!!) },
            )
        }
    }

    suspend fun solveCount(): Int = dao.solveCount()

    /** The next puzzle of the same pack that is neither solved nor removed. */
    suspend fun nextAfter(id: PuzzleId): PuzzleId {
        val (size, level) = id.size to id.level
        var number = (id as? PuzzleId.Pack)?.number ?: 0
        while (true) {
            number++
            val next = PuzzleId.Pack(size, level, number)
            val stored = dao.progress(next.key)
            if (stored == null || (!stored.removed && stored.solvedAt == null)) return next
        }
    }
}

private fun PuzzleId.day(): Long? = (this as? PuzzleId.Daily)?.date?.toEpochDay()

/** Share of cells the player has filled. Printed digits do not count. */
fun Board.percent(): Int {
    val printed = (0 until puzzle.pattern.cellCount).count { puzzle.isPrinted(it) }
    return (filledCells - printed) * 100 / (puzzle.pattern.whiteCount - printed)
}

private fun ProgressEntity.toSummary(): PuzzleSummary? {
    val id = PuzzleId.parse(puzzle) ?: return null
    return PuzzleSummary(
        id = id,
        percent = filledPercent,
        finished = finished,
        everSolved = solvedAt != null,
        bestMillis = bestMillis,
        removed = removed,
        started = !finished && cursor > 0,
    )
}
