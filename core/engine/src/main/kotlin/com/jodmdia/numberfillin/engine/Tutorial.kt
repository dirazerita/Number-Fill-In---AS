package com.jodmdia.numberfillin.engine

/** The 5x5 practice puzzle on the How to play screen. Its middle number is printed from the start. */
object Tutorial {
    private val ROWS = arrayOf(
        "#6774",
        "#6915",
        "79252",
        "1800#",
        "3138#",
    )
    private const val MIDDLE_ROW_SLOT = 2

    val puzzle: Puzzle = Puzzle(
        Pattern.parse(*ROWS),
        IntArray(25) { ROWS[it / 5][it % 5].let { c -> if (c == '#') -1 else c - '0' } },
        intArrayOf(MIDDLE_ROW_SLOT),
    )
}
