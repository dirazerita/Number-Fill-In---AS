package com.jodmdia.numberfillin.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Colours of the printed page. Ink on paper, one accent, nothing else. */
@Immutable
data class PageColors(
    val paper: Color,
    /** Slightly lifted paper for cards and bars. */
    val sheet: Color,
    val ink: Color,
    /** Secondary text. Still at least 4.5:1 on paper and sheet. */
    val softInk: Color,
    /** Thin rules. */
    val rule: Color,
    val accent: Color,
    val onAccent: Color,
    /** Fill behind the selected slot. */
    val selection: Color,
    /** Fill behind slots or numbers that match the selection. */
    val match: Color,
    val mistake: Color,
    val cell: Color,
    val block: Color,
    val isDark: Boolean,
)

private val LightPage = PageColors(
    paper = Color(0xFFF7F2E6),
    sheet = Color(0xFFFFFCF4),
    ink = Color(0xFF1B2A49),
    softInk = Color(0xFF4F5A70),
    rule = Color(0xFFC9C0AB),
    accent = Color(0xFFA63A22),
    onAccent = Color(0xFFFFFFFF),
    selection = Color(0xFFFFDFA3),
    match = Color(0xFFDDE6F5),
    mistake = Color(0xFFB3261E),
    cell = Color(0xFFFFFDF8),
    block = Color(0xFF1B2A49),
    isDark = false,
)

private val DarkPage = PageColors(
    paper = Color(0xFF14181F),
    sheet = Color(0xFF1D232D),
    ink = Color(0xFFEDE6D6),
    softInk = Color(0xFFB4B2AA),
    rule = Color(0xFF444B57),
    accent = Color(0xFFF2A488),
    onAccent = Color(0xFF3A1206),
    selection = Color(0xFF4C380D),
    match = Color(0xFF2C4164),
    mistake = Color(0xFFFFB4AB),
    cell = Color(0xFF232A35),
    block = Color(0xFF05070A),
    isDark = true,
)

private val LightContrastPage = LightPage.copy(
    paper = Color(0xFFFFFFFF),
    sheet = Color(0xFFFFFFFF),
    ink = Color(0xFF000000),
    softInk = Color(0xFF2B2B2B),
    rule = Color(0xFF5A5A5A),
    accent = Color(0xFF7A1F0C),
    selection = Color(0xFFFFD166),
    match = Color(0xFFC7DBFF),
    mistake = Color(0xFF8C0009),
    cell = Color(0xFFFFFFFF),
    block = Color(0xFF000000),
)

private val DarkContrastPage = DarkPage.copy(
    paper = Color(0xFF000000),
    sheet = Color(0xFF0B0B0B),
    ink = Color(0xFFFFFFFF),
    softInk = Color(0xFFE0E0E0),
    rule = Color(0xFF9A9A9A),
    accent = Color(0xFFFFC2AD),
    onAccent = Color(0xFF000000),
    selection = Color(0xFF5A4200),
    match = Color(0xFF1F4A8C),
    mistake = Color(0xFFFFC9C2),
    cell = Color(0xFF161616),
    block = Color(0xFF5E5E5E),
)

fun pageColors(dark: Boolean, highContrast: Boolean): PageColors = when {
    dark && highContrast -> DarkContrastPage
    dark -> DarkPage
    highContrast -> LightContrastPage
    else -> LightPage
}

/** Atkinson Hyperlegible Next, made by the Braille Institute for low vision readers. */
val BodyFont = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_semibold, FontWeight.SemiBold),
    Font(R.font.atkinson_bold, FontWeight.Bold),
)

/** Source Serif 4, for headings like in a printed book. */
val HeadingFont = FontFamily(Font(R.font.source_serif_semibold, FontWeight.SemiBold))

/** Digits that all have the same width. */
const val TABULAR_DIGITS = "tnum"

private val PageTypography = Typography().run {
    fun TextStyle.heading() = copy(fontFamily = HeadingFont, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    fun TextStyle.body() = copy(fontFamily = BodyFont, letterSpacing = 0.sp, fontFeatureSettings = TABULAR_DIGITS)
    copy(
        displayLarge = displayLarge.heading(),
        displayMedium = displayMedium.heading(),
        displaySmall = displaySmall.heading(),
        headlineLarge = headlineLarge.heading(),
        headlineMedium = headlineMedium.heading(),
        headlineSmall = headlineSmall.heading(),
        titleLarge = titleLarge.heading(),
        titleMedium = titleMedium.body().copy(fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
        titleSmall = titleSmall.body().copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        bodyLarge = bodyLarge.body().copy(fontSize = 18.sp, lineHeight = 26.sp),
        bodyMedium = bodyMedium.body().copy(fontSize = 16.sp, lineHeight = 23.sp),
        bodySmall = bodySmall.body().copy(fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = labelLarge.body().copy(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
        labelMedium = labelMedium.body().copy(fontSize = 14.sp, lineHeight = 18.sp),
        labelSmall = labelSmall.body().copy(fontSize = 13.sp, lineHeight = 16.sp),
    )
}

private val PageShapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(3.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp),
)

private val LocalPageColors = staticCompositionLocalOf { LightPage }

object Page {
    val colors: PageColors
        @Composable @ReadOnlyComposable
        get() = LocalPageColors.current
}

@Composable
fun FillInTheme(
    dark: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    content: @Composable () -> Unit,
) {
    val page = pageColors(dark, highContrast)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = page.ink,
        onPrimary = page.paper,
        primaryContainer = page.match,
        onPrimaryContainer = page.ink,
        inversePrimary = page.paper,
        secondary = page.accent,
        onSecondary = page.onAccent,
        secondaryContainer = page.selection,
        onSecondaryContainer = page.ink,
        tertiary = page.accent,
        onTertiary = page.onAccent,
        tertiaryContainer = page.selection,
        onTertiaryContainer = page.ink,
        background = page.paper,
        onBackground = page.ink,
        surface = page.paper,
        onSurface = page.ink,
        surfaceVariant = page.sheet,
        onSurfaceVariant = page.softInk,
        surfaceTint = page.paper,
        surfaceBright = page.sheet,
        surfaceDim = page.paper,
        surfaceContainer = page.sheet,
        surfaceContainerHigh = page.sheet,
        surfaceContainerHighest = page.sheet,
        surfaceContainerLow = page.sheet,
        surfaceContainerLowest = page.sheet,
        inverseSurface = page.ink,
        inverseOnSurface = page.paper,
        error = page.mistake,
        onError = page.paper,
        outline = page.softInk,
        outlineVariant = page.rule,
    )
    CompositionLocalProvider(LocalPageColors provides page, LocalContentColor provides page.ink) {
        MaterialTheme(colorScheme = scheme, typography = PageTypography, shapes = PageShapes, content = content)
    }
}
