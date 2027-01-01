package com.jodmdia.numberfillin

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import com.github.takahirom.roborazzi.captureRoboImage
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleGenerator
import com.jodmdia.numberfillin.print.PrintItem
import com.jodmdia.numberfillin.print.PrintLayout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws print pages in A4 size. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class PrintTest {
    private val layout = PrintLayout("Number Fill-In", { "$it digits" }, "Solution")

    private fun page(name: String, items: List<PrintItem>, solution: Boolean) {
        val bitmap = Bitmap.createBitmap(595 * 2, 842 * 2, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        canvas.scale(2f, 2f)
        layout.drawPage(canvas, RectF(36f, 36f, 559f, 806f), items, solution)
        bitmap.captureRoboImage("src/test/screenshots/$name.png")
    }

    private fun item(size: Int, seed: Long) = PrintItem(PuzzleGenerator.generate(size, Level.MEDIUM, seed), "Puzzle $seed  $size × $size, Medium")

    @Test
    fun onePuzzle() = page("print_one", listOf(item(17, 1)), solution = false)

    @Test
    fun fourPuzzles() = page("print_four", (1L..4L).map { item(13, it) }, solution = false)

    @Test
    fun fourSolutions() = page("print_four_solutions", (1L..4L).map { item(13, it) }, solution = true)
}
