package com.jodmdia.numberfillin.engine

enum class Direction { ACROSS, DOWN }

/** A run of white cells that takes one number. [index] is the position in [Pattern.slots]. */
class Slot(val index: Int, val direction: Direction, val cells: IntArray) {
    val length: Int get() = cells.size
    val start: Int get() = cells[0]
}

/** The black and white layout of a grid. Cells are numbered row by row. */
class Pattern(val size: Int, white: BooleanArray) {
    private val whiteCells = white.copyOf()

    /** Across slots in reading order, then down slots in reading order. */
    val slots: List<Slot>

    /** Slot index for each cell and direction, or -1. */
    val acrossAt = IntArray(size * size) { -1 }
    val downAt = IntArray(size * size) { -1 }

    val cellCount: Int get() = size * size
    val whiteCount: Int = white.count { it }

    init {
        require(white.size == size * size)
        val found = ArrayList<Slot>()
        for (direction in Direction.entries) {
            val step = if (direction == Direction.ACROSS) 1 else size
            val at = if (direction == Direction.ACROSS) acrossAt else downAt
            for (cell in 0 until size * size) {
                if (!white[cell]) continue
                val position = if (direction == Direction.ACROSS) cell % size else cell / size
                if (position > 0 && white[cell - step]) continue
                var length = 1
                while (position + length < size && white[cell + length * step]) length++
                if (length < 2) continue
                val slot = Slot(found.size, direction, IntArray(length) { cell + it * step })
                slot.cells.forEach { at[it] = slot.index }
                found += slot
            }
        }
        slots = found
    }

    fun isWhite(cell: Int): Boolean = whiteCells[cell]

    fun slotAt(cell: Int, direction: Direction): Slot? {
        val index = if (direction == Direction.ACROSS) acrossAt[cell] else downAt[cell]
        return if (index < 0) null else slots[index]
    }

    /** The slot that crosses [slot] in [cell], if there is one. */
    fun crossing(slot: Slot, cell: Int): Slot? =
        slotAt(cell, if (slot.direction == Direction.ACROSS) Direction.DOWN else Direction.ACROSS)

    fun isRotationallySymmetric(): Boolean =
        (0 until cellCount).all { whiteCells[it] == whiteCells[cellCount - 1 - it] }

    /** A grid that mirrors over its diagonal always has a second, mirrored solution. */
    fun isMirrorSymmetric(): Boolean {
        val n = size
        val main = (0 until cellCount).all { whiteCells[it] == whiteCells[(it % n) * n + it / n] }
        // Mirroring over the other diagonal reverses the reading direction, so it is harmless.
        return main
    }

    fun isConnected(): Boolean {
        val first = whiteCells.indexOfFirst { it }
        if (first < 0) return false
        val seen = BooleanArray(cellCount)
        val stack = IntArray(cellCount)
        var top = 0
        stack[top++] = first
        seen[first] = true
        var count = 1
        while (top > 0) {
            val cell = stack[--top]
            val x = cell % size
            val y = cell / size
            for (d in 0 until 4) {
                val next = when (d) {
                    0 -> if (x > 0) cell - 1 else -1
                    1 -> if (x < size - 1) cell + 1 else -1
                    2 -> if (y > 0) cell - size else -1
                    else -> if (y < size - 1) cell + size else -1
                }
                if (next >= 0 && whiteCells[next] && !seen[next]) {
                    seen[next] = true
                    stack[top++] = next
                    count++
                }
            }
        }
        return count == whiteCount
    }

    /** Null when the pattern follows every rule of the spec, else the broken rule. */
    fun firstProblem(): String? {
        if (!isRotationallySymmetric()) return "not rotationally symmetric"
        if (!isConnected()) return "not connected"
        if (slots.any { it.length !in MIN_LENGTH..MAX_LENGTH }) return "slot length out of range"
        if (slots.count { it.length == 2 } * 100 > slots.size * MAX_TWO_DIGIT_PERCENT) return "too many two-digit slots"
        for (cell in 0 until cellCount) {
            if (whiteCells[cell] && acrossAt[cell] < 0 && downAt[cell] < 0) return "cell without a slot"
        }
        val perLength = IntArray(MAX_LENGTH + 1)
        slots.forEach { perLength[it.length]++ }
        if (perLength.any { it > MAX_PER_LENGTH }) return "too many slots of one length"
        return null
    }

    companion object {
        const val MIN_LENGTH = 2
        const val MAX_LENGTH = 9
        const val MAX_TWO_DIGIT_PERCENT = 15

        /** The solver keeps the numbers of one length in the bits of a Long. */
        const val MAX_PER_LENGTH = 64

        /** Builds a pattern from rows, where '#' is black and anything else is white. */
        fun parse(vararg rows: String): Pattern {
            require(rows.all { it.length == rows.size })
            return Pattern(rows.size, BooleanArray(rows.size * rows.size) { rows[it / rows.size][it % rows.size] != '#' })
        }
    }
}
