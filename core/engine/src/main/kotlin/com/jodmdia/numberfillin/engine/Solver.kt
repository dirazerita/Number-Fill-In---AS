package com.jodmdia.numberfillin.engine

/**
 * Exact solver. Slots are variables and the unused numbers of the same length are their domain.
 * Arc consistency on crossings, "every number exactly once", minimum remaining values, backtracking.
 */
class Solver(private val pattern: Pattern, private val numbers: NumberList) {
    private val slots = pattern.slots
    private val crossSlot: Array<IntArray> = Array(slots.size) { s ->
        IntArray(slots[s].length) { p -> pattern.crossing(slots[s], slots[s].cells[p])?.index ?: -1 }
    }
    private val crossPosition: Array<IntArray> = Array(slots.size) { s ->
        IntArray(slots[s].length) { p ->
            val other = crossSlot[s][p]
            if (other < 0) -1 else slots[other].cells.indexOf(slots[s].cells[p])
        }
    }
    private val slotsByLength: List<IntArray> = List(Pattern.MAX_LENGTH + 1) { length ->
        slots.filter { it.length == length }.map { it.index }.toIntArray()
    }

    var nodes: Long = 0
        private set

    class Result(val solutions: List<IntArray>, val complete: Boolean) {
        val isUnique: Boolean get() = complete && solutions.size == 1
    }

    /** Domains that respect digits which are already in the grid. -1 means an empty cell. */
    fun domainsFor(known: IntArray): LongArray = LongArray(slots.size) { s ->
        val slot = slots[s]
        var domain = numbers.all(slot.length)
        for (p in slot.cells.indices) {
            val digit = known[slot.cells[p]]
            if (digit >= 0) domain = domain and numbers.mask(slot.length, p, digit)
        }
        domain
    }

    /**
     * Finds up to [limit] solutions. A solution is the number in each slot.
     * [maxNodes] stops a hopeless search; the result is then not [Result.complete].
     */
    fun solve(known: IntArray, limit: Int = 2, maxNodes: Long = Long.MAX_VALUE): Result {
        nodes = 0
        val found = ArrayList<IntArray>()
        val domains = domainsFor(known)
        val complete = if (propagate(domains)) search(domains, limit, maxNodes, found) else true
        return Result(found, complete)
    }

    /** Returns false when the node limit was hit. */
    private fun search(domains: LongArray, limit: Int, maxNodes: Long, found: MutableList<IntArray>): Boolean {
        if (++nodes > maxNodes) return false
        var best = -1
        var bestCount = Int.MAX_VALUE
        for (s in domains.indices) {
            val count = java.lang.Long.bitCount(domains[s])
            if (count in 2 until bestCount) {
                best = s
                bestCount = count
            }
        }
        if (best < 0) {
            found += IntArray(slots.size) { s ->
                numbers.byLength[slots[s].length][java.lang.Long.numberOfTrailingZeros(domains[s])]
            }
            return true
        }
        var rest = domains[best]
        while (rest != 0L) {
            val bit = rest and -rest
            rest = rest xor bit
            val next = domains.copyOf()
            next[best] = bit
            if (propagate(next) && !search(next, limit, maxNodes, found)) return false
            if (found.size >= limit) return true
        }
        return true
    }

    /** Narrows [domains] until nothing changes. Returns false on a contradiction. */
    fun propagate(domains: LongArray): Boolean {
        while (true) {
            val crossings = crossingRound(domains)
            if (crossings < 0) return false
            val singles = singlesRound(domains)
            if (singles < 0) return false
            if (crossings == 0 && singles == 0) return true
        }
    }

    /** One pass over all crossings. Returns the number of changed domains or -1 on a contradiction. */
    fun crossingRound(domains: LongArray): Int = crossingRound(domains, Int.MAX_VALUE)

    /** As above, but only compares crossings where both slots together have at most [width] numbers left. */
    fun crossingRound(domains: LongArray, width: Int): Int {
        var changed = 0
        for (s in slots.indices) {
            if (slots[s].direction != Direction.ACROSS) break
            val length = slots[s].length
            for (p in 0 until length) {
                val other = crossSlot[s][p]
                if (other < 0) continue
                if (width != Int.MAX_VALUE &&
                    java.lang.Long.bitCount(domains[s]) + java.lang.Long.bitCount(domains[other]) > width
                ) continue
                val q = crossPosition[s][p]
                val otherLength = slots[other].length
                var keepHere = 0L
                var keepThere = 0L
                for (digit in 0..9) {
                    val here = domains[s] and numbers.mask(length, p, digit)
                    if (here == 0L) continue
                    val there = domains[other] and numbers.mask(otherLength, q, digit)
                    if (there == 0L) continue
                    keepHere = keepHere or here
                    keepThere = keepThere or there
                }
                if (keepHere == 0L || keepThere == 0L) return -1
                if (keepHere != domains[s]) {
                    domains[s] = keepHere
                    changed++
                }
                if (keepThere != domains[other]) {
                    domains[other] = keepThere
                    changed++
                }
            }
        }
        return changed
    }

    /** A decided number leaves all other slots, and a number with one slot left takes that slot. */
    private fun singlesRound(domains: LongArray): Int {
        var changed = 0
        for (length in slotsByLength.indices) {
            val group = slotsByLength[length]
            if (group.isEmpty()) continue
            var decided = 0L
            for (s in group) {
                val domain = domains[s]
                if (domain and (domain - 1) == 0L) {
                    if (domain == 0L || decided and domain != 0L) return -1
                    decided = decided or domain
                }
            }
            var once = 0L
            var twice = 0L
            for (s in group) {
                val domain = domains[s]
                if (domain and (domain - 1) != 0L) {
                    val reduced = domain and decided.inv()
                    if (reduced == 0L) return -1
                    if (reduced != domain) {
                        domains[s] = reduced
                        changed++
                    }
                }
                twice = twice or (once and domains[s])
                once = once or domains[s]
            }
            if (once != numbers.all(length)) return -1
            val single = once and twice.inv()
            if (single != 0L) {
                for (s in group) {
                    val only = domains[s] and single
                    if (only != 0L && only != domains[s]) {
                        if (only and (only - 1) != 0L) return -1
                        domains[s] = only
                        changed++
                    }
                }
            }
        }
        return changed
    }

    companion object {
        /** The digits that are printed before the player starts. */
        fun printedDigits(puzzle: Puzzle): IntArray =
            IntArray(puzzle.pattern.cellCount) { if (puzzle.isPrinted(it)) puzzle.solution[it] else -1 }

        /** The proof the whole app rests on: exactly one solution, and it is the stored one. */
        fun hasExactlyOneSolution(puzzle: Puzzle): Boolean {
            val result = Solver(puzzle.pattern, puzzle.numbers).solve(printedDigits(puzzle))
            return result.isUnique && result.solutions[0].contentEquals(puzzle.numberInSlot)
        }
    }
}
