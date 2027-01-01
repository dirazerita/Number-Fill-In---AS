package com.jodmdia.numberfillin.engine

/**
 * Compact binary file with all shipped puzzles.
 *
 * Header: "NFI1", number of packs (1 byte). Per pack: size (1), level code (1), count (2), byte length (4).
 * Then the packs. Per puzzle: byte length (2), then a bit stream with half of the symmetric pattern,
 * the number of starters (2 bits), their slots (8 bits each) and the digits of the white cells,
 * three digits in ten bits.
 */
object PuzzlePack {
    private val MAGIC = byteArrayOf('N'.code.toByte(), 'F'.code.toByte(), 'I'.code.toByte(), '1'.code.toByte())

    data class Key(val size: Int, val level: Level)

    /** An opened pack file. Puzzles are decoded only when asked for. */
    class Archive internal constructor(private val bytes: ByteArray, private val index: Map<Key, IntArray>) {
        val keys: Set<Key> get() = index.keys

        fun count(size: Int, level: Level): Int = index[Key(size, level)]?.size ?: 0

        /** [number] counts from 1. Null when it lies behind the end of the pack. */
        fun puzzle(size: Int, level: Level, number: Int): Puzzle? {
            val offset = index[Key(size, level)]?.getOrNull(number - 1) ?: return null
            return decode(size, bytes, offset + 2)
        }
    }

    fun write(packs: Map<Key, List<Puzzle>>): ByteArray {
        val header = java.io.ByteArrayOutputStream()
        val body = java.io.ByteArrayOutputStream()
        header.write(MAGIC)
        header.write(packs.size)
        for ((key, puzzles) in packs) {
            val start = body.size()
            for (puzzle in puzzles) {
                require(puzzle.size == key.size)
                val data = encode(puzzle)
                body.write(data.size shr 8)
                body.write(data.size)
                body.write(data)
            }
            val length = body.size() - start
            header.write(key.size)
            header.write(key.level.code.code)
            header.write(puzzles.size shr 8)
            header.write(puzzles.size)
            for (shift in intArrayOf(24, 16, 8, 0)) header.write(length shr shift)
        }
        header.write(body.toByteArray())
        return header.toByteArray()
    }

    fun read(bytes: ByteArray): Archive {
        require(bytes.size > 5 && MAGIC.indices.all { bytes[it] == MAGIC[it] }) { "Not a puzzle pack" }
        fun u8(at: Int) = bytes[at].toInt() and 0xff
        val packCount = u8(4)
        var at = 5
        var offset = 5 + packCount * 8
        val index = LinkedHashMap<Key, IntArray>()
        repeat(packCount) {
            val size = u8(at)
            val level = requireNotNull(Level.of(u8(at + 1).toChar())) { "Unknown level" }
            val count = (u8(at + 2) shl 8) or u8(at + 3)
            at += 8
            index[Key(size, level)] = IntArray(count) {
                val entry = offset
                offset += 2 + ((u8(offset) shl 8) or u8(offset + 1))
                entry
            }
        }
        require(offset == bytes.size) { "Puzzle pack is damaged" }
        return Archive(bytes, index)
    }

    fun encode(puzzle: Puzzle): ByteArray {
        val pattern = puzzle.pattern
        val out = BitWriter()
        for (cell in 0..pattern.cellCount / 2) out.write(if (pattern.isWhite(cell)) 1 else 0, 1)
        out.write(puzzle.starters.size, 2)
        puzzle.starters.forEach { out.write(it, 8) }
        val digits = (0 until pattern.cellCount).filter { pattern.isWhite(it) }.map { puzzle.solution[it] }
        for (group in digits.chunked(3)) {
            out.write(group.fold(0) { acc, d -> acc * 10 + d }, if (group.size == 3) 10 else if (group.size == 2) 7 else 4)
        }
        return out.toByteArray()
    }

    fun decode(size: Int, bytes: ByteArray, offset: Int = 0): Puzzle {
        val cells = size * size
        val input = BitReader(bytes, offset)
        val white = BooleanArray(cells)
        for (cell in 0..cells / 2) {
            white[cell] = input.read(1) == 1
            white[cells - 1 - cell] = white[cell]
        }
        val starters = IntArray(input.read(2)) { input.read(8) }
        val solution = IntArray(cells) { -1 }
        val open = (0 until cells).filter { white[it] }
        for (group in open.chunked(3)) {
            var value = input.read(if (group.size == 3) 10 else if (group.size == 2) 7 else 4)
            for (cell in group.asReversed()) {
                solution[cell] = value % 10
                value /= 10
            }
        }
        return Puzzle(Pattern(size, white), solution, starters)
    }

    private class BitWriter {
        private val out = java.io.ByteArrayOutputStream()
        private var current = 0
        private var used = 0

        fun write(value: Int, bits: Int) {
            for (bit in bits - 1 downTo 0) {
                current = (current shl 1) or ((value shr bit) and 1)
                if (++used == 8) {
                    out.write(current)
                    current = 0
                    used = 0
                }
            }
        }

        fun toByteArray(): ByteArray {
            if (used > 0) out.write(current shl (8 - used))
            return out.toByteArray()
        }
    }

    private class BitReader(private val bytes: ByteArray, offset: Int) {
        private var position = offset * 8

        fun read(bits: Int): Int {
            var value = 0
            repeat(bits) {
                value = (value shl 1) or ((bytes[position shr 3].toInt() shr (7 - (position and 7))) and 1)
                position++
            }
            return value
        }
    }
}
