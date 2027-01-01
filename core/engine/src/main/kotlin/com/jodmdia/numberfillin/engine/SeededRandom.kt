package com.jodmdia.numberfillin.engine

/**
 * SplitMix64. Own implementation on purpose: a daily puzzle must be the same on every device,
 * in every app version and with every Kotlin version. Never change the output of this class.
 */
class SeededRandom(seed: Long) {
    private var state = seed

    fun nextLong(): Long {
        state += GOLDEN
        return mix(state)
    }

    /** Uniform value in 0 until [bound]. */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        // Multiply-shift on 31 random bits. The bias is below one in a million for our bounds.
        val bits = nextLong() ushr 33
        return ((bits * bound) ushr 31).toInt()
    }

    /** True with a probability of [percent] in 100. */
    fun chance(percent: Int): Boolean = nextInt(100) < percent

    fun shuffle(array: IntArray) {
        for (i in array.size - 1 downTo 1) {
            val j = nextInt(i + 1)
            val t = array[i]
            array[i] = array[j]
            array[j] = t
        }
    }

    companion object {
        private const val GOLDEN = -0x61c8864680b583ebL

        internal fun mix(value: Long): Long {
            var z = value
            z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
            z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
            return z xor (z ushr 31)
        }

        /** Stable 64-bit seed for a text key such as a puzzle id. */
        fun seedFor(key: String): Long {
            var h = -0x340d631b7bdddcdbL // FNV-1a offset basis
            for (c in key) {
                h = h xor c.code.toLong()
                h *= 0x100000001b3L
            }
            return mix(h)
        }
    }
}
