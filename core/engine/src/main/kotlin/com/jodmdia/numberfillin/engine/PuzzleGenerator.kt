package com.jodmdia.numberfillin.engine

/**
 * Turns a seed into a finished puzzle. The same size, level and seed always give the same puzzle.
 * Changing anything here changes the daily puzzle for everyone, so a test pins the output.
 */
object PuzzleGenerator {
    val SIZES = intArrayOf(9, 11, 13, 15, 17)

    private const val MIN_BLACK_PERCENT = 16
    private const val BLACK_PERCENT_RANGE = 12
    private const val SEARCH_LIMIT = 20_000L

    fun generate(size: Int, level: Level, seed: Long): Puzzle {
        require(size in SIZES) { "Unsupported size $size" }
        val random = SeededRandom(seed)
        while (true) {
            val puzzle = candidate(size, random) ?: continue
            val grade = LogicSolver(puzzle).grade()
            if (grade.solved && levelOf(grade) == level) return puzzle
        }
    }

    /** A random puzzle with exactly one solution, whatever its level. Null when this draw failed. */
    fun candidate(size: Int, random: SeededRandom): Puzzle? {
        val pattern = PatternGenerator(size, random).generate(MIN_BLACK_PERCENT + random.nextInt(BLACK_PERCENT_RANGE))
        val digits = Filler.fill(pattern, random) ?: return null
        var puzzle = Puzzle(pattern, digits, IntArray(0))
        while (true) {
            val result = Solver(pattern, puzzle.numbers).solve(Solver.printedDigits(puzzle), maxNodes = SEARCH_LIMIT)
            if (!result.complete) return null
            if (result.isUnique) return puzzle
            if (puzzle.starters.size == Puzzle.MAX_STARTERS) return null
            // Print one of the slots that differ between two solutions, so the other solution is gone.
            val other = result.solutions.first { !it.contentEquals(puzzle.numberInSlot) }
            val different = other.indices.filter { other[it] != puzzle.numberInSlot[it] }
            puzzle = puzzle.withStarters(puzzle.starters + different[random.nextInt(different.size)])
        }
    }

    /**
     * The levels differ by the hardest step a person needs:
     * Easy uses only digits that already stand in the grid, Medium compares up to 6 open numbers of
     * crossing slots at once, Hard up to 12, Expert more than that or a look-ahead of one.
     */
    fun levelOf(grade: Grade): Level = when {
        grade.lookAheads > 0 || grade.widest > 12 -> Level.EXPERT
        grade.widest > 6 -> Level.HARD
        grade.widest > 0 -> Level.MEDIUM
        else -> Level.EASY
    }
}
