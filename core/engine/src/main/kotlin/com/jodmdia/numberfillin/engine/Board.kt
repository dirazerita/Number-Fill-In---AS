package com.jodmdia.numberfillin.engine

/**
 * Contents of the grid. Each cell holds 0 when empty, 1 to 10 for an inked digit and
 * 11 to 20 for a pencilled digit. Immutable from the outside.
 */
class Entries private constructor(private val codes: ByteArray) {
    val size: Int get() = codes.size

    fun code(cell: Int): Int = codes[cell].toInt()

    /** The digit in [cell], or -1. */
    fun digit(cell: Int): Int = codes[cell].let { if (it <= 0) -1 else (it - 1) % 10 }

    fun isPencil(cell: Int): Boolean = codes[cell] > 10

    fun digits(): IntArray = IntArray(codes.size) { digit(it) }

    fun apply(move: Move): Entries = changed(move) { it.after }

    fun revert(move: Move): Entries = changed(move) { it.before }

    private inline fun changed(move: Move, value: (CellChange) -> Int): Entries {
        val next = codes.copyOf()
        for (change in move.changes) next[change.cell] = value(change).toByte()
        return Entries(next)
    }

    /** One letter per cell, for storage. */
    fun encode(): String = String(CharArray(codes.size) { 'A' + codes[it].toInt() })

    override fun equals(other: Any?): Boolean = other is Entries && codes.contentEquals(other.codes)

    override fun hashCode(): Int = codes.contentHashCode()

    companion object {
        fun inkCode(digit: Int): Int = digit + 1

        fun pencilCode(digit: Int): Int = digit + 11

        /** The grid at the start: only the printed digits. */
        fun start(puzzle: Puzzle): Entries = Entries(
            ByteArray(puzzle.pattern.cellCount) { if (puzzle.isPrinted(it)) inkCode(puzzle.solution[it]).toByte() else 0 },
        )

        /** Null when [text] cannot belong to a grid with [cells] cells. */
        fun decode(text: String, cells: Int): Entries? {
            if (text.length != cells || text.any { it - 'A' !in 0..20 }) return null
            return Entries(ByteArray(cells) { (text[it] - 'A').toByte() })
        }
    }
}

data class CellChange(val cell: Int, val before: Int, val after: Int)

/** What one action of the player changed. Enough to undo and redo it. */
data class Move(val changes: List<CellChange>) {
    fun encode(): String = changes.joinToString(";") { "${it.cell},${it.before},${it.after}" }

    companion object {
        fun decode(text: String): Move? = runCatching {
            Move(
                text.split(';').map { part ->
                    val (cell, before, after) = part.split(',').map { it.toInt() }
                    CellChange(cell, before, after)
                },
            )
        }.getOrNull()
    }
}

enum class SlotState {
    EMPTY,

    /** Some cells are filled. */
    PARTIAL,

    /** The slot shows a number from the list that no other slot shows. */
    GOOD,

    /** Every cell is filled, but the number is not in the list. */
    NOT_IN_LIST,

    /** The same number stands in two slots. */
    TWICE,
}

/** Everything the screen needs to know about a grid. Built once per change. */
class Board(val puzzle: Puzzle, val entries: Entries) {
    private val pattern = puzzle.pattern
    private val numbers = puzzle.numbers

    /** Number in each slot, or -1 while a cell is empty. */
    val reading: IntArray = IntArray(pattern.slots.size) { index ->
        var number = 0
        for (cell in pattern.slots[index].cells) {
            val digit = entries.digit(cell)
            if (digit < 0) return@IntArray -1
            number = number * 10 + digit
        }
        number
    }

    val slotStates: List<SlotState>

    /** Slot that shows a number, for every number in use. Only complete slots count, never parts of them. */
    private val slotOfNumber = HashMap<Int, Int>()

    /** Cells that belong to a slot with a conflict. */
    val conflictCells: Set<Int>

    val filledCells: Int = (0 until pattern.cellCount).count { entries.digit(it) >= 0 }

    /** True when every slot holds its own number from the list. With one solution, that is the solution. */
    val isSolved: Boolean

    init {
        val uses = HashMap<Int, Int>()
        for (slot in pattern.slots) {
            val number = reading[slot.index]
            if (number >= 0 && isListed(slot, number)) uses.merge(number, 1, Int::plus)
        }
        slotStates = pattern.slots.map { slot ->
            val number = reading[slot.index]
            when {
                number < 0 -> if (slot.cells.any { entries.digit(it) >= 0 }) SlotState.PARTIAL else SlotState.EMPTY
                !isListed(slot, number) -> SlotState.NOT_IN_LIST
                uses.getValue(number) > 1 -> SlotState.TWICE
                else -> SlotState.GOOD
            }
        }
        for (slot in pattern.slots) {
            if (slotStates[slot.index] == SlotState.GOOD || slotStates[slot.index] == SlotState.TWICE) {
                slotOfNumber.putIfAbsent(reading[slot.index], slot.index)
            }
        }
        conflictCells = pattern.slots
            .filter { slotStates[it.index] == SlotState.NOT_IN_LIST || slotStates[it.index] == SlotState.TWICE }
            .flatMapTo(HashSet()) { it.cells.asIterable() }
        isSolved = slotStates.all { it == SlotState.GOOD }
    }

    /** A number with a leading zero is shorter than its slot, so it can never be in the list. */
    private fun isListed(slot: Slot, number: Int): Boolean = numbers.contains(slot.length, number)

    fun slotOf(number: Int): Int? = slotOfNumber[number]

    fun isUsed(number: Int): Boolean = number in slotOfNumber

    /** Used, but at least one of its digits is only pencilled. */
    fun isPencilled(number: Int): Boolean {
        val slot = slotOfNumber[number] ?: return false
        return pattern.slots[slot].cells.any { entries.isPencil(it) }
    }

    val usedCount: Int get() = slotOfNumber.size

    /** Unused numbers that agree with what crosses or already stands in [slot]. */
    fun numbersFor(slot: Slot): List<Int> {
        val complete = reading[slot.index] >= 0
        return numbers.byLength[slot.length].filter { number ->
            (!isUsed(number) || slotOf(number) == slot.index) && slot.cells.indices.all { p ->
                val cell = slot.cells[p]
                val digit = entries.digit(cell)
                digit < 0 || digit == NumberList.digitOf(number, slot.length, p) || (complete && !isHeld(slot, cell))
            }
        }
    }

    /** Open slots where [number] can still go without changing a digit. */
    fun slotsFor(number: Int): List<Slot> {
        val length = NumberList.lengthOf(number)
        slotOf(number)?.let { return listOf(pattern.slots[it]) }
        return pattern.slots.filter { slot ->
            slot.length == length && reading[slot.index] < 0 && slot.cells.indices.all { p ->
                val digit = entries.digit(slot.cells[p])
                digit < 0 || digit == NumberList.digitOf(number, length, p)
            }
        }
    }

    /** True when another good number, or the printed grid, needs the digit in [cell]. */
    private fun isHeld(slot: Slot, cell: Int): Boolean {
        if (puzzle.isPrinted(cell)) return true
        val crossing = pattern.crossing(slot, cell) ?: return false
        return slotStates[crossing.index] == SlotState.GOOD
    }

    // ---- Moves. Each returns null when it would change nothing or is not allowed. ----

    /** Writes [number] into [slot]. If it stands somewhere else, it moves. Printed digits never change. */
    fun place(slot: Slot, number: Int, pencil: Boolean): Move? {
        if (NumberList.lengthOf(number) != slot.length || !isListed(slot, number)) return null
        val target = HashMap<Int, Int>()
        val old = slotOf(number)
        if (old != null && old != slot.index) {
            if (pattern.slots[old].index in puzzle.starters) return null
            cellsToErase(pattern.slots[old]).forEach { target[it] = 0 }
        }
        for (p in slot.cells.indices) {
            val cell = slot.cells[p]
            val digit = NumberList.digitOf(number, slot.length, p)
            if (puzzle.isPrinted(cell)) {
                if (puzzle.solution[cell] != digit) return null
                continue
            }
            val keepsInk = pencil && entries.digit(cell) == digit && !entries.isPencil(cell)
            target[cell] = if (pencil && !keepsInk) Entries.pencilCode(digit) else Entries.inkCode(digit)
        }
        return move(target)
    }

    /** Writes one digit. */
    fun type(cell: Int, digit: Int, pencil: Boolean): Move? {
        if (!pattern.isWhite(cell) || puzzle.isPrinted(cell)) return null
        return move(mapOf(cell to if (pencil) Entries.pencilCode(digit) else Entries.inkCode(digit)))
    }

    fun eraseCell(cell: Int): Move? {
        if (!pattern.isWhite(cell) || puzzle.isPrinted(cell)) return null
        return move(mapOf(cell to 0))
    }

    /** Empties [slot] but keeps digits that crossing numbers still need. */
    fun eraseSlot(slot: Slot): Move? = move(cellsToErase(slot).associateWith { 0 })

    /** Turns all pencil marks into ink, or removes them. */
    fun finishPencil(keep: Boolean): Move? = move(
        (0 until pattern.cellCount).filter { entries.isPencil(it) }
            .associateWith { if (keep) Entries.inkCode(entries.digit(it)) else 0 },
    )

    val hasPencil: Boolean get() = (0 until pattern.cellCount).any { entries.isPencil(it) }

    private fun cellsToErase(slot: Slot): List<Int> {
        val own = slot.cells.filter { !puzzle.isPrinted(it) && entries.digit(it) >= 0 }
        val free = own.filter { !isHeld(slot, it) }
        return free.ifEmpty { own }
    }

    private fun move(target: Map<Int, Int>): Move? {
        val changes = target.entries
            .filter { entries.code(it.key) != it.value }
            .sortedBy { it.key }
            .map { CellChange(it.key, entries.code(it.key), it.value) }
        return if (changes.isEmpty()) null else Move(changes)
    }

    /** Filled cells that differ from the solution. */
    fun wrongCells(): Set<Int> =
        (0 until pattern.cellCount).filterTo(HashSet()) { entries.digit(it) >= 0 && entries.digit(it) != puzzle.solution[it] }
}
