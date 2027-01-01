package com.jodmdia.numberfillin.engine

/** Makes random crossword patterns with half-turn symmetry in which every white cell is crossed. */
class PatternGenerator(private val size: Int, private val random: SeededRandom) {

    private val n = size
    private val cells = n * n
    private val white = BooleanArray(cells)

    /** Returns a pattern that passes [Pattern.firstProblem]. [blackPercent] steers the density. */
    fun generate(blackPercent: Int): Pattern {
        while (true) {
            val pattern = attempt(blackPercent) ?: continue
            if (pattern.firstProblem() == null && !pattern.isMirrorSymmetric()) return pattern
        }
    }

    private fun attempt(blackPercent: Int): Pattern? {
        white.fill(true)
        val order = IntArray(cells) { it }
        random.shuffle(order)
        val target = cells * blackPercent / 100
        var black = 0
        var twoDigitBudget = cells / 40
        // First pass: reach the wanted density. Second pass: split runs that are still too long.
        for (pass in 0 until 2) {
            for (cell in order) {
                if (pass == 0 && black >= target) break
                if (!white[cell]) continue
                if (pass == 1 && !inLongRun(cell)) continue
                val twin = cells - 1 - cell
                white[cell] = false
                white[twin] = false
                val shortest = minOf(shortestRunAround(cell), shortestRunAround(twin))
                val allowed = shortest >= 3 || (shortest == 2 && twoDigitBudget > 0)
                if (allowed) {
                    black += if (cell == twin) 1 else 2
                    if (shortest == 2) twoDigitBudget--
                } else {
                    white[cell] = true
                    white[twin] = true
                }
            }
        }
        for (cell in 0 until cells) if (white[cell] && inLongRun(cell)) return null
        return Pattern(n, white)
    }

    private fun run(cell: Int, step: Int, room: Int): Int {
        var length = 0
        while (length < room && white[cell + (length + 1) * step]) length++
        return length
    }

    private fun inLongRun(cell: Int): Boolean {
        val x = cell % n
        val y = cell / n
        return run(cell, -1, x) + run(cell, 1, n - 1 - x) + 1 > Pattern.MAX_LENGTH ||
            run(cell, -n, y) + run(cell, n, n - 1 - y) + 1 > Pattern.MAX_LENGTH
    }

    /** Shortest run that touches the black cell [cell]. An empty side does not count. */
    private fun shortestRunAround(cell: Int): Int {
        val x = cell % n
        val y = cell / n
        var shortest = Int.MAX_VALUE
        fun check(length: Int) {
            if (length in 1 until shortest) shortest = length
        }
        check(run(cell, -1, x))
        check(run(cell, 1, n - 1 - x))
        check(run(cell, -n, y))
        check(run(cell, n, n - 1 - y))
        return shortest
    }
}
