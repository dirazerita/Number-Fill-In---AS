package com.jodmdia.numberfillin.common

import android.text.format.DateUtils
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.jodmdia.numberfillin.R
import com.jodmdia.numberfillin.engine.Level
import com.jodmdia.numberfillin.engine.PuzzleId
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 7:42 or 1:07:42, in the digits and order of the current locale. */
fun formatTime(millis: Long): String = DateUtils.formatElapsedTime(millis / 1_000)

@get:StringRes
val Level.label: Int
    get() = when (this) {
        Level.EASY -> R.string.level_easy
        Level.MEDIUM -> R.string.level_medium
        Level.HARD -> R.string.level_hard
        Level.EXPERT -> R.string.level_expert
    }

@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
@ReadOnlyComposable
fun formatDate(date: LocalDate, style: FormatStyle = FormatStyle.LONG): String =
    DateTimeFormatter.ofLocalizedDate(style).withLocale(currentLocale()).format(date)

@Composable
@ReadOnlyComposable
fun sizeLabel(size: Int): String = stringResource(R.string.size_label, size)

/** "13 × 13, Medium" */
@Composable
@ReadOnlyComposable
fun packLabel(size: Int, level: Level): String = stringResource(R.string.puzzle_title, sizeLabel(size), stringResource(level.label))

/** "Puzzle 12" or the date of a daily puzzle. */
@Composable
@ReadOnlyComposable
fun puzzleLabel(id: PuzzleId): String = when (id) {
    is PuzzleId.Pack -> stringResource(R.string.puzzle_number, id.number)
    is PuzzleId.Daily -> formatDate(id.date, FormatStyle.MEDIUM)
}
