package com.jodmdia.numberfillin.device

import android.os.Bundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleGenerator
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EngineSpeedTest {
    /** The limit from the specification: one 13 x 13 Medium puzzle in under two seconds. */
    @Test
    fun generatesMediumPuzzlesInTime() {
        val times = (1L..60L).map { seed ->
            val start = System.nanoTime()
            PuzzleGenerator.generate(13, Level.MEDIUM, seed)
            (System.nanoTime() - start) / 1_000_000.0
        }
        val line = "RESULT 13x13 Medium on ${android.os.Build.MODEL}: first %.1f ms, median %.1f ms, slowest %.1f ms".format(times.first(), times.sorted()[30], times.max())
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply { putString("speed", line) })
        assertTrue(line, times.max() < 2_000)
    }
}
