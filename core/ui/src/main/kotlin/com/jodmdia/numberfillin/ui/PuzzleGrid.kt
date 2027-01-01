package com.jodmdia.numberfillin.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.jodmdia.numberfillin.engine.Board
import com.jodmdia.numberfillin.engine.PlaySession
import com.jodmdia.numberfillin.engine.Slot
import com.jodmdia.numberfillin.engine.Tutorial
import kotlin.math.max
import kotlin.math.min

/** What to point out in the grid. */
@Immutable
data class GridMarks(
    val selectedSlot: Int? = null,
    /** Cell that takes the next typed digit. */
    val cursor: Int? = null,
    val matchingSlots: Set<Int> = emptySet(),
    val conflicts: Set<Int> = emptySet(),
    val mistakes: Set<Int> = emptySet(),
)

/** Zoom and position of the grid. Scale 1 shows all of it. */
@Stable
class GridView {
    var scale by mutableFloatStateOf(1f)
        private set
    var origin by mutableStateOf(Offset.Zero)
        private set
    internal var viewport by mutableStateOf(IntSize.Zero)

    private fun limit(value: Offset, scale: Float): Offset {
        val minX = viewport.width * (1 - scale)
        val minY = viewport.height * (1 - scale)
        return Offset(value.x.coerceIn(minX, 0f), value.y.coerceIn(minY, 0f))
    }

    internal fun transform(centroid: Offset, pan: Offset, zoom: Float) {
        val next = (scale * zoom).coerceIn(1f, MAX_SCALE)
        origin = limit(centroid - (centroid - origin) * (next / scale) + pan, next)
        scale = next
    }

    /** Steps through 1x, 1.6x and 2.4x. Zooming in centres [cell] of a grid with [n] cells a side. */
    fun step(cell: Int?, n: Int) {
        val next = STEPS.firstOrNull { it > scale + 0.05f } ?: 1f
        val x = ((cell ?: (n * n / 2)) % n + 0.5f) / n
        val y = ((cell ?: (n * n / 2)) / n + 0.5f) / n
        origin = limit(
            Offset(viewport.width * (0.5f - x * next), viewport.height * (0.5f - y * next)),
            next,
        )
        scale = next
    }

    /** Cell under [position], in pixels from the top left of the grid. */
    fun cellAt(position: Offset, n: Int): Int? {
        if (viewport.width == 0) return null
        if (position.x < 0 || position.y < 0 || position.x >= viewport.width || position.y >= viewport.height) return null
        val cell = viewport.width * scale / n
        val x = ((position.x - origin.x) / cell).toInt()
        val y = ((position.y - origin.y) / cell).toInt()
        return if (x in 0 until n && y in 0 until n) y * n + x else null
    }

    private companion object {
        const val MAX_SCALE = 3f
        val STEPS = floatArrayOf(1.6f, 2.4f)
    }
}

@Composable
fun PuzzleGrid(
    board: Board,
    modifier: Modifier = Modifier,
    marks: GridMarks = GridMarks(),
    view: GridView = remember { GridView() },
    largePrint: Boolean = false,
    /** Gives every cell its own node for TalkBack. Null keeps the grid a single picture. */
    describeCell: ((Int) -> String)? = null,
    onCellTap: ((Int) -> Unit)? = null,
) {
    val n = board.puzzle.size
    val colors = Page.colors
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val density = LocalDensity.current
    val tap by rememberUpdatedState(onCellTap)
    val cellPx = view.viewport.width * view.scale / n
    // Digits follow the cell size, not the system font size, so they never get cut off.
    val digits = remember(cellPx, largePrint, colors, density) {
        if (cellPx < 1f) null else DigitSet.measure(cellPx, largePrint, density) { text, style -> measurer.measure(text, style) }
    }
    Box(
        modifier
            .aspectRatio(1f)
            .clipToBounds()
            .onSizeChanged { view.viewport = it }
            .then(
                if (onCellTap == null) {
                    Modifier
                } else {
                    Modifier
                        .pointerInput(n) { detectTransformGestures { centroid, pan, zoom, _ -> view.transform(centroid, pan, zoom) } }
                        .pointerInput(n) { detectTapGestures { position -> view.cellAt(position, n)?.let { tap?.invoke(it) } } }
                },
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawGrid(board, marks, view.origin, cellPx, digits, colors, density)
        }
        if (describeCell != null) CellNodes(board, marks, view, describeCell, onCellTap)
    }
}

/** Ten digits in three styles, measured once per cell size. */
private class DigitSet(val ink: List<TextLayoutResult>, val printed: List<TextLayoutResult>, val pencil: List<TextLayoutResult>) {
    companion object {
        fun measure(cell: Float, largePrint: Boolean, density: Density, measure: (String, TextStyle) -> TextLayoutResult): DigitSet {
            fun style(share: Float, weight: FontWeight) = TextStyle(
                fontFamily = BodyFont,
                fontWeight = weight,
                fontSize = with(density) { (cell * share).toSp() },
                fontFeatureSettings = TABULAR_DIGITS,
            )
            val share = if (largePrint) 0.84f else 0.68f
            fun set(style: TextStyle) = (0..9).map { measure(it.toString(), style) }
            return DigitSet(
                ink = set(style(share, if (largePrint) FontWeight.Bold else FontWeight.SemiBold)),
                printed = set(style(share, FontWeight.Bold)),
                pencil = set(style(share * 0.8f, FontWeight.Normal)),
            )
        }
    }
}

private fun DrawScope.drawGrid(
    board: Board,
    marks: GridMarks,
    origin: Offset,
    cell: Float,
    digits: DigitSet?,
    colors: PageColors,
    density: Density,
) {
    val puzzle = board.puzzle
    val pattern = puzzle.pattern
    val n = puzzle.size
    val hair = with(density) { 1.dp.toPx() }
    fun topLeft(index: Int) = Offset(origin.x + index % n * cell, origin.y + index / n * cell)
    fun slotRect(slot: Slot): Rect {
        val first = topLeft(slot.cells.first())
        val last = topLeft(slot.cells.last())
        return Rect(first, Offset(last.x + cell, last.y + cell))
    }

    drawRect(colors.block, origin, Size(cell * n, cell * n))
    val selected = marks.selectedSlot?.let { pattern.slots[it] }
    val selectedCells = selected?.cells?.toSet() ?: emptySet()
    val matchCells = HashSet<Int>()
    marks.matchingSlots.forEach { slot -> pattern.slots[slot].cells.forEach { matchCells += it } }

    for (index in 0 until pattern.cellCount) {
        if (!pattern.isWhite(index)) continue
        val at = topLeft(index)
        if (at.x > size.width || at.y > size.height || at.x + cell < 0 || at.y + cell < 0) continue
        val fill = when (index) {
            in selectedCells -> colors.selection
            in matchCells -> colors.match
            else -> if (puzzle.isPrinted(index)) colors.paper else colors.cell
        }
        drawRect(fill, at + Offset(hair / 2, hair / 2), Size(cell - hair, cell - hair))
        val digit = board.entries.digit(index)
        if (digit >= 0 && digits != null) {
            val pencil = board.entries.isPencil(index)
            val set = if (puzzle.isPrinted(index)) digits.printed else if (pencil) digits.pencil else digits.ink
            val layout = set[digit]
            val wrong = index in marks.conflicts || index in marks.mistakes
            drawText(
                layout,
                color = if (wrong) colors.mistake else if (pencil) colors.softInk else colors.ink,
                topLeft = at + Offset((cell - layout.size.width) / 2f, (cell - layout.size.height) / 2f),
            )
            if (pencil) {
                // A dotted line marks pencil without relying on the lighter colour.
                val y = at.y + cell * 0.9f
                drawLine(
                    colors.softInk, Offset(at.x + cell * 0.22f, y), Offset(at.x + cell * 0.78f, y), hair * 1.5f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(hair * 2, hair * 2)),
                )
            }
        }
        if (index in marks.conflicts) {
            // Two strokes in the corner, so a conflict shows without colour.
            for (i in 1..2) {
                val d = cell * 0.16f * i
                drawLine(colors.mistake, Offset(at.x + cell - d, at.y + hair), Offset(at.x + cell - hair, at.y + d), hair * 1.5f)
            }
        }
        if (index in marks.mistakes) {
            drawLine(
                colors.mistake, at + Offset(cell * 0.12f, cell * 0.88f), at + Offset(cell * 0.88f, cell * 0.12f),
                hair * 2, StrokeCap.Round,
            )
        }
    }

    val dashes = PathEffect.dashPathEffect(floatArrayOf(hair * 4, hair * 3))
    for (slot in marks.matchingSlots) {
        if (slot == marks.selectedSlot) continue
        val rect = slotRect(pattern.slots[slot]).deflate(hair * 1.5f)
        drawRect(colors.ink, rect.topLeft, rect.size, style = Stroke(hair * 1.5f, pathEffect = dashes))
    }
    if (selected != null) {
        val rect = slotRect(selected).deflate(hair)
        drawRoundRect(colors.ink, rect.topLeft, rect.size, CornerRadius(hair * 2), style = Stroke(hair * 2.5f))
    }
    marks.cursor?.let { index ->
        val at = topLeft(index)
        val inset = hair * 3
        drawRect(colors.accent, at + Offset(inset, inset), Size(cell - 2 * inset, cell - 2 * inset), style = Stroke(hair * 2.5f))
    }
    drawRect(colors.ink, origin, Size(cell * n, cell * n), style = Stroke(hair * 2))
}

/** Invisible boxes that let a screen reader walk through the grid cell by cell. */
@Composable
private fun CellNodes(
    board: Board,
    marks: GridMarks,
    view: GridView,
    describe: (Int) -> String,
    onCellTap: ((Int) -> Unit)?,
) {
    val pattern = board.puzzle.pattern
    val n = pattern.size
    val cells = remember(pattern) { (0 until pattern.cellCount).filter { pattern.isWhite(it) } }
    val selected = marks.selectedSlot?.let { pattern.slots[it].cells.toSet() } ?: emptySet()
    Layout(
        content = {
            for (cell in cells) {
                Box(
                    Modifier.semantics {
                        contentDescription = describe(cell)
                        this.selected = cell in selected
                        if (onCellTap != null) onClick { onCellTap(cell); true }
                    },
                )
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) { measurables, constraints ->
        val side = max(1, (constraints.maxWidth * view.scale / n).toInt())
        val placeables = measurables.map { it.measure(Constraints.fixed(side, side)) }
        layout(constraints.maxWidth, constraints.maxHeight) {
            placeables.forEachIndexed { i, placeable ->
                val x = (view.origin.x + cells[i] % n * constraints.maxWidth * view.scale / n).toInt()
                val y = (view.origin.y + cells[i] / n * constraints.maxWidth * view.scale / n).toInt()
                if (x > -side && y > -side && x < constraints.maxWidth && y < constraints.maxHeight) placeable.place(x, y)
            }
        }
    }
}

/** Small picture of a pattern, for lists. */
@Composable
fun PatternThumbnail(board: Board, modifier: Modifier = Modifier) {
    val colors = Page.colors
    Canvas(modifier) {
        val pattern = board.puzzle.pattern
        val side = min(size.width, size.height)
        val cell = side / pattern.size
        drawRect(colors.cell, Offset.Zero, Size(side, side))
        for (index in 0 until pattern.cellCount) {
            val at = Offset(index % pattern.size * cell, index / pattern.size * cell)
            if (!pattern.isWhite(index)) {
                drawRect(colors.block, at, Size(cell + 0.5f, cell + 0.5f))
            } else if (board.entries.digit(index) >= 0) {
                drawRect(colors.softInk, at + Offset(cell * 0.3f, cell * 0.3f), Size(cell * 0.4f, cell * 0.4f))
            }
        }
        drawRect(colors.ink, Offset.Zero, Size(side, side), style = Stroke(1.dp.toPx()))
    }
}

@Preview
@Composable
private fun PuzzleGridPreview() {
    FillInTheme {
        val session = remember {
            val start = PlaySession.start(Tutorial.puzzle)
            val slot = Tutorial.puzzle.pattern.slots[0]
            start.play(start.board.place(slot, Tutorial.puzzle.numberInSlot[0], pencil = true)!!)
        }
        PuzzleGrid(session.board, Modifier.size(300.dp), GridMarks(selectedSlot = 5, matchingSlots = setOf(1, 3), conflicts = setOf(1)))
    }
}
