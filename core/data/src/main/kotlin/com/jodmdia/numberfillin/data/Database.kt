package com.jodmdia.numberfillin.data

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

/** State of one puzzle the player has opened or removed. */
@Entity(tableName = "progress", indices = [Index("size", "level"), Index("updatedAt")])
data class ProgressEntity(
    @PrimaryKey val puzzle: String,
    val size: Int,
    val level: String,
    /** Day of a daily puzzle as epoch day, else null. */
    val day: Long?,
    /** Grid contents, one letter per cell. Kept for lists; the moves are the source of truth. */
    val cells: String,
    val cursor: Int,
    val filledPercent: Int,
    val elapsedMillis: Long,
    val hintsUsed: Int,
    val hintsGranted: Int,
    val updatedAt: Long,
    /** Time of the first solve, or null. */
    val solvedAt: Long?,
    val bestMillis: Long?,
    /** True while the grid itself is solved. A reset puzzle keeps [solvedAt] but is no longer finished. */
    val finished: Boolean,
    val removed: Boolean,
)

@Entity(tableName = "moves", primaryKeys = ["puzzle", "position"])
data class MoveEntity(val puzzle: String, val position: Int, val changes: String)

@Entity(tableName = "solves", indices = [Index("puzzle")])
data class SolveEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val puzzle: String,
    val size: Int,
    val level: String,
    val day: Long?,
    /** Local calendar day of the solve as epoch day. */
    val solvedOn: Long,
    val elapsedMillis: Long,
    val hintsUsed: Int,
)

/** A pack puzzle that was made on this device after the shipped ones. */
@Entity(tableName = "made_puzzles", primaryKeys = ["size", "level", "number"])
class MadePuzzleEntity(
    val size: Int,
    val level: String,
    val number: Int,
    @ColumnInfo(typeAffinity = ColumnInfo.BLOB) val data: ByteArray,
)

data class BestTime(val size: Int, val level: String, val bestMillis: Long, val solved: Int)

data class Totals(val solved: Int, val elapsedMillis: Long)

@Dao
abstract class PuzzleDao {
    @Query("SELECT * FROM progress WHERE puzzle = :puzzle")
    abstract suspend fun progress(puzzle: String): ProgressEntity?

    @Query("SELECT * FROM moves WHERE puzzle = :puzzle ORDER BY position")
    abstract suspend fun moves(puzzle: String): List<MoveEntity>

    @Query("SELECT * FROM progress WHERE finished = 0 AND removed = 0 AND (cursor > 0 OR filledPercent > 0) ORDER BY updatedAt DESC LIMIT :limit")
    abstract fun started(limit: Int): Flow<List<ProgressEntity>>

    @Query("SELECT * FROM progress WHERE size = :size AND level = :level AND day IS NULL")
    abstract fun packProgress(size: Int, level: String): Flow<List<ProgressEntity>>

    @Query("SELECT * FROM progress WHERE day BETWEEN :from AND :to")
    abstract fun dailyProgress(from: Long, to: Long): Flow<List<ProgressEntity>>

    @Query("SELECT size, level, MIN(elapsedMillis) AS bestMillis, COUNT(DISTINCT puzzle) AS solved FROM solves GROUP BY size, level")
    abstract fun bestTimes(): Flow<List<BestTime>>

    @Query("SELECT COUNT(*) AS solved, COALESCE(SUM(elapsedMillis), 0) AS elapsedMillis FROM solves")
    abstract fun totals(): Flow<Totals>

    /** Days on which the daily puzzle of that same day was solved. */
    @Query("SELECT DISTINCT day FROM solves WHERE day IS NOT NULL AND day = solvedOn")
    abstract fun daysSolvedOnTime(): Flow<List<Long>>

    @Query("SELECT DISTINCT day FROM solves WHERE day IS NOT NULL")
    abstract fun daysSolved(): Flow<List<Long>>

    @Query("SELECT COUNT(*) FROM solves")
    abstract suspend fun solveCount(): Int

    @Upsert
    abstract suspend fun saveProgress(progress: ProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    protected abstract suspend fun insertMove(move: MoveEntity)

    @Query("DELETE FROM moves WHERE puzzle = :puzzle AND position >= :position")
    protected abstract suspend fun deleteMovesFrom(puzzle: String, position: Int)

    @Insert
    protected abstract suspend fun insertSolve(solve: SolveEntity)

    /** One action of the player: the move and the new grid land in storage together or not at all. */
    @Transaction
    open suspend fun saveMove(progress: ProgressEntity, move: MoveEntity, solve: SolveEntity?) {
        deleteMovesFrom(move.puzzle, move.position)
        insertMove(move)
        saveProgress(progress)
        if (solve != null) insertSolve(solve)
    }

    @Transaction
    open suspend fun restart(progress: ProgressEntity) {
        deleteMovesFrom(progress.puzzle, 0)
        saveProgress(progress)
    }

    @Query("UPDATE progress SET elapsedMillis = :elapsed WHERE puzzle = :puzzle AND finished = 0")
    abstract suspend fun saveTime(puzzle: String, elapsed: Long)

    @Query("UPDATE progress SET removed = 0 WHERE size = :size AND level = :level")
    abstract suspend fun bringBack(size: Int, level: String)

    @Query("SELECT COUNT(*) FROM made_puzzles WHERE size = :size AND level = :level")
    abstract fun madeCount(size: Int, level: String): Flow<Int>

    @Query("SELECT * FROM made_puzzles WHERE size = :size AND level = :level AND number = :number")
    abstract suspend fun madePuzzle(size: Int, level: String, number: Int): MadePuzzleEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    abstract suspend fun insertMade(puzzle: MadePuzzleEntity)
}

@Database(
    entities = [ProgressEntity::class, MoveEntity::class, SolveEntity::class, MadePuzzleEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class PuzzleDatabase : RoomDatabase() {
    abstract fun puzzles(): PuzzleDao
}
