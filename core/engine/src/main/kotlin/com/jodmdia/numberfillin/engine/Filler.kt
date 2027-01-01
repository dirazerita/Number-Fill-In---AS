package com.jodmdia.numberfillin.engine

/**
 * Writes random digits into a pattern. No number starts with zero, no number appears twice and
 * all ten digits are used about equally often.
 */
object Filler {
    private const val REPAIR_ROUNDS = 40

    /** Returns digits per cell (-1 for black), or null when duplicates could not be removed. */
    fun fill(pattern: Pattern, random: SeededRandom): IntArray? {
        val cells = pattern.cellCount
        val isStart = BooleanArray(cells)
        pattern.slots.forEach { isStart[it.start] = true }
        val digits = IntArray(cells) { -1 }
        val used = IntArray(10)

        fun draw(cell: Int): Int {
            var best = -1
            var bestScore = Int.MAX_VALUE
            for (digit in (if (isStart[cell]) 1 else 0)..9) {
                val score = used[digit] * 100 + random.nextInt(400)
                if (score < bestScore) {
                    bestScore = score
                    best = digit
                }
            }
            return best
        }

        val order = (0 until cells).filter { pattern.isWhite(it) }.toIntArray()
        random.shuffle(order)
        for (cell in order) {
            digits[cell] = draw(cell)
            used[digits[cell]]++
        }
        repeat(REPAIR_ROUNDS) {
            val seen = HashSet<Int>()
            var clean = true
            for (slot in pattern.slots) {
                val number = slot.cells.fold(0) { acc, cell -> acc * 10 + digits[cell] }
                if (seen.add(number)) continue
                clean = false
                val cell = slot.cells[random.nextInt(slot.length)]
                used[digits[cell]]--
                digits[cell] = draw(cell)
                used[digits[cell]]++
            }
            if (clean) return digits
        }
        return null
    }
}
