package com.jodmdia.numberfillin.engine

enum class Level(val code: Char) {
    EASY('E'), MEDIUM('M'), HARD('H'), EXPERT('X');

    companion object {
        fun of(code: Char): Level? = entries.firstOrNull { it.code == code }
    }
}

/**
 * A complete puzzle. [solution] holds a digit for every white cell and -1 for black cells.
 * [starters] are slots that are printed in the grid from the start.
 */
class Puzzle(val pattern: Pattern, solution: IntArray, starters: IntArray) {
    val solution: IntArray = solution.copyOf()
    val starters: IntArray = starters.copyOf()

    /** The number in each slot. At most nine digits, so it always fits an Int. */
    val numberInSlot: IntArray = IntArray(pattern.slots.size) { index ->
        pattern.slots[index].cells.fold(0) { acc, cell -> acc * 10 + this.solution[cell] }
    }

    /** All numbers, grouped by length and sorted, as the player sees them. */
    val numbers: NumberList = NumberList(pattern, numberInSlot)

    val size: Int get() = pattern.size

    private val printed = BooleanArray(pattern.cellCount).also { flags ->
        starters.forEach { slot -> pattern.slots[slot].cells.forEach { flags[it] = true } }
    }

    /** True for cells of a starter number. The player cannot change them. */
    fun isPrinted(cell: Int): Boolean = printed[cell]

    fun withStarters(slots: IntArray): Puzzle = Puzzle(pattern, solution, slots)

    /** Null when the fill follows the rules, else the broken rule. */
    fun firstFillProblem(): String? {
        for (slot in pattern.slots) {
            if (slot.cells.any { solution[it] !in 0..9 }) return "cell without a digit"
            if (solution[slot.start] == 0) return "number starts with zero"
        }
        if (numberInSlot.toSet().size != numberInSlot.size) return "number appears twice"
        if (starters.size > MAX_STARTERS) return "too many starters"
        return null
    }

    companion object {
        const val MAX_STARTERS = 2
    }
}

/** The printed list. A number is addressed by its length and its bit in that length group. */
class NumberList(pattern: Pattern, numberInSlot: IntArray) {
    /** Index is the length. Each group is sorted from small to large. */
    val byLength: List<IntArray> = List(Pattern.MAX_LENGTH + 1) { length ->
        pattern.slots.filter { it.length == length }.map { numberInSlot[it.index] }.toIntArray().apply { sort() }
    }

    val lengths: List<Int> = byLength.indices.filter { byLength[it].isNotEmpty() }

    val count: Int = byLength.sumOf { it.size }

    /** Masks of the numbers with a given digit at a given position. */
    private val masks: Array<LongArray> = Array(byLength.size) { length ->
        LongArray(length * 10).also { table ->
            byLength[length].forEachIndexed { bit, number ->
                for (position in 0 until length) {
                    table[position * 10 + digitOf(number, length, position)] =
                        table[position * 10 + digitOf(number, length, position)] or (1L shl bit)
                }
            }
        }
    }

    fun mask(length: Int, position: Int, digit: Int): Long = masks[length][position * 10 + digit]

    fun all(length: Int): Long {
        val size = byLength[length].size
        return if (size == 64) -1L else (1L shl size) - 1
    }

    fun bitOf(length: Int, number: Int): Int = byLength[length].binarySearch(number).let { if (it < 0) -1 else it }

    fun contains(length: Int, number: Int): Boolean = bitOf(length, number) >= 0

    companion object {
        private val POWERS = IntArray(10).also { p ->
            p[0] = 1
            for (i in 1..9) p[i] = p[i - 1] * 10
        }

        fun digitOf(number: Int, length: Int, position: Int): Int = number / POWERS[length - 1 - position] % 10

        fun lengthOf(number: Int): Int = number.toString().length
    }
}
