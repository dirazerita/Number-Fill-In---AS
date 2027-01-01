package com.jodmdia.numberfillin.engine

/** Human-style steps, from easy to hard. */
enum class Technique {
    /** Only one number of this length is still open. */
    ONLY_ONE_OF_LENGTH,

    /** With the digits in the grid, this number has only one place left. */
    ONLY_ONE_PLACE,

    /** With the digits in the grid, only this number fits the slot. */
    DIGIT_MATCH,

    /** Comparing the open numbers of crossing slots leaves one number. */
    ELIMINATION,

    /** Trying a number and following the crossings leads to a dead end, so it is ruled out. */
    LOOK_AHEAD,
}

/**
 * One logical step. [evidence] holds the positions in the slot whose digits already stand in the grid.
 */
class Step(val technique: Technique, val slot: Int, val number: Int, val evidence: IntArray)

/**
 * How a puzzle solves. [comparisons] counts crossings that ruled numbers out, [widest] is how many numbers
 * had to be compared at once in the hardest of them, [lookAheads] counts trials that led to a dead end.
 */
class Grade(val solved: Boolean, val counts: IntArray, val comparisons: Int, val widest: Int, val lookAheads: Int) {
    fun count(technique: Technique): Int = counts[technique.ordinal]

    val hardest: Technique
        get() = when {
            lookAheads > 0 -> Technique.LOOK_AHEAD
            widest > 0 -> Technique.ELIMINATION
            else -> Technique.entries.last { counts[it.ordinal] > 0 }
        }

    /** One number for reports. Techniques are weighted by how much work they are on paper. */
    val score: Int
        get() = count(Technique.ONLY_ONE_OF_LENGTH) + 2 * count(Technique.ONLY_ONE_PLACE) +
            2 * count(Technique.DIGIT_MATCH) + 3 * comparisons + 5 * widest + 100 * lookAheads
}

/** Solves a puzzle the way a person does. Used for grading and for hints. */
class LogicSolver(private val puzzle: Puzzle) {
    private val pattern = puzzle.pattern
    private val numbers = puzzle.numbers
    private val slots = pattern.slots
    private val solver = Solver(pattern, numbers)

    private inner class State(val known: IntArray) {
        val domains: LongArray = solver.domainsFor(known)
        val placed = BooleanArray(slots.size)
        val open = LongArray(Pattern.MAX_LENGTH + 1) { numbers.all(it) }
        var comparisons = 0
        var widest = 0
        var lookAheads = 0

        init {
            refreshPlaced()
        }

        /** Marks slots whose cells are all known and removes their numbers from the open list. */
        fun refreshPlaced(): Int {
            var count = 0
            for (slot in slots) {
                if (placed[slot.index]) continue
                if (slot.cells.any { known[it] < 0 }) continue
                val number = slot.cells.fold(0) { acc, cell -> acc * 10 + known[cell] }
                val bit = numbers.bitOf(slot.length, number)
                placed[slot.index] = true
                count++
                if (bit >= 0) {
                    open[slot.length] = open[slot.length] and (1L shl bit).inv()
                    domains[slot.index] = 1L shl bit
                }
            }
            if (count > 0) removeUsed()
            return count
        }

        private fun removeUsed() {
            for (slot in slots) {
                if (!placed[slot.index]) domains[slot.index] = domains[slot.index] and open[slot.length]
            }
        }

        /** Open numbers that agree with the digits in the grid. Ignores anything else we know. */
        fun fitting(slot: Slot): Long {
            var fit = open[slot.length]
            for (p in slot.cells.indices) {
                val digit = known[slot.cells[p]]
                if (digit >= 0) fit = fit and numbers.mask(slot.length, p, digit)
            }
            return fit
        }

        fun place(step: Step) {
            val slot = slots[step.slot]
            for (p in slot.cells.indices) known[slot.cells[p]] = NumberList.digitOf(step.number, slot.length, p)
            refreshPlaced()
            for (other in slots) {
                if (!placed[other.index]) domains[other.index] = domains[other.index] and fitting(other)
            }
        }

        fun evidence(slot: Slot): IntArray = slot.cells.indices.filter { known[slot.cells[it]] >= 0 }.toIntArray()

        fun step(technique: Technique, slot: Slot, bit: Long): Step {
            val number = numbers.byLength[slot.length][java.lang.Long.numberOfTrailingZeros(bit)]
            return Step(technique, slot.index, number, evidence(slot))
        }

        fun next(): Step? = onlyOfLength() ?: onlyPlaceOrMatch() ?: deep()

        private fun onlyOfLength(): Step? {
            for (length in numbers.lengths) {
                val left = open[length]
                if (left == 0L || left and (left - 1) != 0L) continue
                val slot = slots.firstOrNull { it.length == length && !placed[it.index] } ?: continue
                return step(Technique.ONLY_ONE_OF_LENGTH, slot, left)
            }
            return null
        }

        private fun onlyPlaceOrMatch(): Step? {
            var match: Step? = null
            for (length in numbers.lengths) {
                if (open[length] == 0L) continue
                var once = 0L
                var twice = 0L
                for (slot in slots) {
                    if (slot.length != length || placed[slot.index]) continue
                    val fit = fitting(slot)
                    if (match == null && fit != 0L && fit and (fit - 1) == 0L) match = step(Technique.DIGIT_MATCH, slot, fit)
                    twice = twice or (once and fit)
                    once = once or fit
                }
                val single = java.lang.Long.lowestOneBit(once and twice.inv())
                if (single != 0L) {
                    val slot = slots.first { it.length == length && !placed[it.index] && fitting(it) and single != 0L }
                    // A slot that also has no other fitting number is easier to explain by its digits.
                    val technique = if (fitting(slot) == single) Technique.DIGIT_MATCH else Technique.ONLY_ONE_PLACE
                    return step(technique, slot, single)
                }
            }
            return match
        }

        private fun decided(): Pair<Slot, Long>? {
            for (length in numbers.lengths) {
                var once = 0L
                var twice = 0L
                for (slot in slots) {
                    if (slot.length != length || placed[slot.index]) continue
                    val domain = domains[slot.index]
                    if (domain != 0L && domain and (domain - 1) == 0L) return slot to domain
                    twice = twice or (once and domain)
                    once = once or domain
                }
                val single = java.lang.Long.lowestOneBit(once and twice.inv())
                if (single != 0L) {
                    return slots.first { it.length == length && !placed[it.index] && domains[it.index] and single != 0L } to single
                }
            }
            return null
        }

        private fun deep(): Step? {
            var technique = Technique.ELIMINATION
            var rung = 0
            while (true) {
                decided()?.let { (slot, bit) -> return step(technique, slot, bit) }
                // Like a person, first compare crossings with few numbers left, then widen the view.
                val changed = solver.crossingRound(domains, WIDTHS[rung])
                if (changed < 0) return null
                if (changed > 0) {
                    comparisons += changed
                    widest = maxOf(widest, WIDTHS[rung])
                    rung = 0
                } else if (rung < WIDTHS.lastIndex) {
                    rung++
                } else {
                    if (!lookAhead()) return null
                    technique = Technique.LOOK_AHEAD
                    rung = 0
                }
            }
        }

        /** Rules out one number by trying it. Returns false when one trial is never enough. */
        private fun lookAhead(): Boolean {
            val order = slots.filter { !placed[it.index] }.sortedBy { java.lang.Long.bitCount(domains[it.index]) }
            for (slot in order) {
                var rest = domains[slot.index]
                while (rest != 0L) {
                    val bit = java.lang.Long.lowestOneBit(rest)
                    rest = rest xor bit
                    val trial = domains.copyOf()
                    trial[slot.index] = bit
                    if (!solver.propagate(trial)) {
                        domains[slot.index] = domains[slot.index] xor bit
                        lookAheads++
                        return true
                    }
                }
            }
            return false
        }
    }

    /** The easiest next step for the digits in [known], where -1 is an empty cell. */
    fun nextStep(known: IntArray): Step? = State(known.copyOf()).next()

    /** Solves from the printed digits and measures the work. */
    fun grade(): Grade {
        val state = State(Solver.printedDigits(puzzle))
        val counts = IntArray(Technique.entries.size)
        while (state.placed.any { !it }) {
            val step = state.next() ?: return Grade(false, counts, state.comparisons, state.widest, state.lookAheads)
            counts[step.technique.ordinal]++
            state.place(step)
        }
        return Grade(true, counts, state.comparisons, state.widest, state.lookAheads)
    }

    private companion object {
        /** How many numbers a person compares at once. The last rung covers every possible crossing. */
        val WIDTHS = intArrayOf(4, 6, 8, 12, 16, 24, 32, 48, 128)
    }
}
