package com.jodmdia.numberfillin.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** Original line icons, drawn on a 24 unit grid with one pen width. */
object PageIcons {
    val Back = line("Back", "M19 12H5M11 6L5 12L11 18", mirrored = true)
    val Forward = line("Forward", "M9 5L16 12L9 19", mirrored = true)
    val Backward = line("Backward", "M15 5L8 12L15 19", mirrored = true)
    val Undo = line("Undo", "M4 9H14.5A5 5 0 0 1 14.5 19H9M8 4.5L3.5 9L8 13.5")
    val Redo = line("Redo", "M20 9H9.5A5 5 0 0 0 9.5 19H15M16 4.5L20.5 9L16 13.5")
    val Pencil = line("Pencil", "M4 20L5.2 15.4L16.2 4.4A1.6 1.6 0 0 1 18.5 4.4L19.6 5.5A1.6 1.6 0 0 1 19.6 7.8L8.6 18.8ZM14 6.6L17.4 10")
    val Hint = line("Hint", "M9 17.5H15M10 20.5H14M9 17.5C9 14.5 6 13.5 6 9.5A6 6 0 0 1 18 9.5C18 13.5 15 14.5 15 17.5")
    val Keypad = line("Keypad", "M4 4H9V9H4ZM15 4H20V9H15ZM4 15H9V20H4ZM15 15H20V20H15Z")
    val Erase = line("Erase", "M8.5 19.5L3.8 14.8A1.4 1.4 0 0 1 3.8 12.8L12.6 4A1.4 1.4 0 0 1 14.6 4L20 9.4A1.4 1.4 0 0 1 20 11.4L11.9 19.5ZM8.2 8.4L15.6 15.8M8.5 19.5H20.5")
    val Zoom = line("Zoom", "M10.5 4A6.5 6.5 0 1 1 10.5 17A6.5 6.5 0 1 1 10.5 4M15.3 15.3L20.5 20.5M10.5 7.5V13.5M7.5 10.5H13.5")
    val More = line("More", "M12 5.2V5.3M12 11.95V12.05M12 18.7V18.8", width = 3f)
    val Check = line("Check", "M4.5 12.5L10 18L20 6.5")
    val Close = line("Close", "M5.5 5.5L18.5 18.5M18.5 5.5L5.5 18.5")
    val Calendar = line("Calendar", "M4 6H20V20H4ZM4 10.5H20M8.5 3.5V7.5M15.5 3.5V7.5")
    val Statistics = line("Statistics", "M4 20H20M7 20V12M12 20V5M17 20V9")
    val Settings = line("Settings", "M4 7H13M17 7H20M4 17H7M11 17H20M15 5A2 2 0 1 1 15 9A2 2 0 1 1 15 5M9 15A2 2 0 1 1 9 19A2 2 0 1 1 9 15")
    val Help = line("Help", "M12 3.5A8.5 8.5 0 1 1 12 20.5A8.5 8.5 0 1 1 12 3.5M9.5 9.5A2.5 2.5 0 1 1 13.2 11.7C12.3 12.2 12 12.8 12 13.8M12 16.8V16.9")
    val Print = line("Print", "M7 9V4H17V9M7 17H4V9H20V17H17M7 14H17V20.5H7Z")

    private fun line(name: String, path: String, mirrored: Boolean = false, width: Float = 1.9f): ImageVector =
        ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f, autoMirror = mirrored)
            .addPath(
                pathData = addPathNodes(path),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
            .build()
}
