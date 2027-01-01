package com.jodmdia.numberfillin.print

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.common.label
import com.jodmdia.numberfillin.data.PuzzleSource
import com.jodmdia.numberfillin.engine.Puzzle
import com.jodmdia.numberfillin.engine.PuzzleId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileOutputStream
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import javax.inject.Inject
import kotlin.math.min

/** One puzzle with the words printed above it. */
class PrintItem(val puzzle: Puzzle, val title: String)

/** Draws puzzles for paper: black on white, one or four to a page, solutions on a page of their own. */
class PrintLayout(private val appName: String, private val digitsLabel: (Int) -> String, private val solutionLabel: String) {
    private val regular = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    private val bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)

    fun drawPage(canvas: Canvas, area: RectF, items: List<PrintItem>, solution: Boolean) {
        val title = paint(11f, regular)
        canvas.drawText(if (solution) "$appName: $solutionLabel" else appName, area.left, area.top + 10f, title)
        val body = RectF(area.left, area.top + 20f, area.right, area.bottom)
        if (items.size == 1) {
            drawItem(canvas, body, items[0], solution)
            return
        }
        val gap = 20f
        val width = (body.width() - gap) / 2
        val height = (body.height() - gap) / 2
        items.forEachIndexed { i, item ->
            val x = body.left + i % 2 * (width + gap)
            val y = body.top + i / 2 * (height + gap)
            drawItem(canvas, RectF(x, y, x + width, y + height), item, solution)
        }
    }

    private fun drawItem(canvas: Canvas, area: RectF, item: PrintItem, solution: Boolean) {
        val title = paint(min(14f, area.width() / 18f), bold)
        canvas.drawText(item.title, area.left, area.top + title.textSize, title)
        val top = area.top + title.textSize * 1.7f
        val share = if (solution) 1f else 0.6f
        val side = min(area.width(), (area.bottom - top) * share)
        val left = area.left + (area.width() - side) / 2
        drawGrid(canvas, left, top, side, item.puzzle, solution)
        if (!solution) drawNumbers(canvas, RectF(area.left, top + side + 10f, area.right, area.bottom), item.puzzle)
    }

    private fun drawGrid(canvas: Canvas, left: Float, top: Float, side: Float, puzzle: Puzzle, solution: Boolean) {
        val n = puzzle.size
        val cell = side / n
        val line = Paint().apply {
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
            color = Color.BLACK
            isAntiAlias = true
        }
        val fill = Paint().apply { color = Color.BLACK }
        val digit = paint(cell * 0.68f, regular).apply { textAlign = Paint.Align.CENTER }
        val printed = paint(cell * 0.68f, bold).apply { textAlign = Paint.Align.CENTER }
        for (index in 0 until n * n) {
            val x = left + index % n * cell
            val y = top + index / n * cell
            if (!puzzle.pattern.isWhite(index)) {
                canvas.drawRect(x, y, x + cell, y + cell, fill)
                continue
            }
            canvas.drawRect(x, y, x + cell, y + cell, line)
            if (solution || puzzle.isPrinted(index)) {
                val paint = if (puzzle.isPrinted(index)) printed else digit
                canvas.drawText(puzzle.solution[index].toString(), x + cell / 2, y + cell / 2 - (paint.ascent() + paint.descent()) / 2, paint)
            }
        }
        line.strokeWidth = 1.4f
        canvas.drawRect(left, top, left + side, top + side, line)
    }

    /** Picks the largest type size at which the whole list fits. */
    private fun drawNumbers(canvas: Canvas, area: RectF, puzzle: Puzzle) {
        var size = LARGEST_TYPE
        while (size > SMALLEST_TYPE && layoutNumbers(null, area, puzzle, size) > area.bottom) size -= 0.5f
        layoutNumbers(canvas, area, puzzle, size)
    }

    /** Flows the numbers in lines and returns the bottom of the last one. Draws only with a [canvas]. */
    private fun layoutNumbers(canvas: Canvas?, area: RectF, puzzle: Puzzle, size: Float): Float {
        val text = paint(size, regular)
        val head = paint(size * 0.85f, bold)
        val line = size * 1.35f
        var y = area.top + size
        for (length in puzzle.numbers.lengths) {
            var x = area.left
            val label = digitsLabel(length)
            canvas?.drawText(label, x, y, head)
            x += head.measureText(label) + size
            for (number in puzzle.numbers.byLength[length]) {
                val word = number.toString()
                val width = text.measureText(word)
                if (x + width > area.right) {
                    x = area.left + size
                    y += line
                }
                canvas?.drawText(word, x, y, text)
                x += width + size * 0.9f
            }
            y += line * 1.15f
        }
        return y - line
    }

    private fun paint(size: Float, face: Typeface) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = size
        typeface = face
    }

    private companion object {
        const val LARGEST_TYPE = 16f
        const val SMALLEST_TYPE = 5f
    }
}

class PuzzlePrinter @Inject constructor(private val source: PuzzleSource) {

    /** Opens the system print dialog. Returns false when the device cannot print. [activity] must be an activity. */
    suspend fun print(activity: Context, ids: List<PuzzleId>): Boolean {
        val manager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val items = ids.map { PrintItem(source.puzzle(it), title(activity, it)) }
        val solution = activity.getString(if (items.size > 1) R.string.print_solutions else R.string.print_solution)
        val layout = PrintLayout(activity.getString(R.string.app_name), { activity.getString(R.string.group_digits, it) }, solution)
        return withContext(Dispatchers.Main) {
            runCatching {
                manager.print(
                    activity.getString(R.string.app_name),
                    Adapter(activity, items, layout),
                    PrintAttributes.Builder().setColorMode(PrintAttributes.COLOR_MODE_MONOCHROME).build(),
                )
            }.isSuccess
        }
    }

    private fun title(context: Context, id: PuzzleId): String {
        val locale = context.resources.configuration.locales[0]
        val name = when (id) {
            is PuzzleId.Pack -> context.getString(R.string.puzzle_number, id.number)
            is PuzzleId.Daily -> DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(id.date)
        }
        val pack = context.getString(R.string.puzzle_title, context.getString(R.string.size_label, id.size), context.getString(id.level.label))
        return "$name  $pack"
    }

    private class Adapter(private val context: Context, private val items: List<PrintItem>, private val layout: PrintLayout) :
        PrintDocumentAdapter() {
        private var document: PrintedPdfDocument? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal?.isCanceled == true) return callback.onLayoutCancelled()
            document?.close()
            document = PrintedPdfDocument(context, newAttributes)
            val info = PrintDocumentInfo.Builder("number-fill-in.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PAGES)
                .build()
            callback.onLayoutFinished(info, oldAttributes != newAttributes)
        }

        override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor, cancellationSignal: CancellationSignal?, callback: WriteResultCallback) {
            val pdf = document ?: return callback.onWriteFailed(null)
            try {
                for (number in 0 until PAGES) {
                    if (pages.none { number in it.start..it.end }) continue
                    val page: PdfDocument.Page = pdf.startPage(number)
                    layout.drawPage(page.canvas, margins(page), items, solution = number == PAGES - 1)
                    pdf.finishPage(page)
                }
                FileOutputStream(destination.fileDescriptor).use { pdf.writeTo(it) }
                callback.onWriteFinished(pages)
            } catch (e: java.io.IOException) {
                callback.onWriteFailed(e.localizedMessage)
            } finally {
                pdf.close()
                document = null
            }
        }

        /** The printable area with at least half an inch of white around it. */
        private fun margins(page: PdfDocument.Page): RectF {
            val rect = RectF(page.info.contentRect)
            val paper = RectF(0f, 0f, page.info.pageWidth.toFloat(), page.info.pageHeight.toFloat())
            paper.inset(MARGIN, MARGIN)
            rect.intersect(paper)
            return rect
        }

        override fun onFinish() {
            document?.close()
            document = null
        }

        private companion object {
            /** Puzzles first, solutions second. */
            const val PAGES = 2
            const val MARGIN = 36f
        }
    }
}
