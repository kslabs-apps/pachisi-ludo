package com.ks.ludo.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ks.ludo.engine.LudoColor

/** The suite's colours (KS-Suite DESIGN.md, section 3). */
private val Light = lightColorScheme(
    primary = Color(0xFF0F6B63), onPrimary = Color.White,
    background = Color(0xFFF7F4EE), onBackground = Color(0xFF1F1B16),
    surface = Color(0xFFFDFBF7), onSurface = Color(0xFF1F1B16), onSurfaceVariant = Color(0xFF5E554A),
    surfaceContainerLow = Color(0xFFFDFBF7), surfaceContainer = Color(0xFFFDFBF7),
    surfaceContainerHigh = Color(0xFFFDFBF7), surfaceContainerHighest = Color(0xFFEFE9DF),
    outline = Color(0xFF6E655A), outlineVariant = Color(0x381F1B16),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF5FD4C4), onPrimary = Color(0xFF0D201E),
    background = Color(0xFF161513), onBackground = Color(0xFFEFE9DE),
    surface = Color(0xFF1C1A18), onSurface = Color(0xFFEFE9DE), onSurfaceVariant = Color(0xFFAAA398),
    surfaceContainerLow = Color(0xFF1C1A18), surfaceContainer = Color(0xFF1C1A18),
    surfaceContainerHigh = Color(0xFF262421), surfaceContainerHighest = Color(0xFF262421),
    outline = Color(0xFF8F897F), outlineVariant = Color(0x38EFE9DE),
)

/** One player's colour and what is drawn on top of it. */
@Immutable
class Dye(val fill: Color, val on: Color)

/** The board: dyed cloth on an ivory ground, or on a dark one. */
@Immutable
class BoardColors(
    private val dyes: List<Dye>,
    /** The squares of the track. */
    val cell: Color,
    val line: Color,
    /** The thread: patterns on dyed cloth and the ring inside a token. */
    val thread: Color,
    /** The rim of a token and the star of a safe square. */
    val ink: Color,
    val mark: Color,
) {
    operator fun get(color: LudoColor): Dye = dyes[color.ordinal]
}

private val Ivory = Color(0xFFFDFBF7)
private val Ink = Color(0xFF1F1B16)

private val LightBoard = BoardColors(
    dyes = listOf(Dye(Color(0xFFB5362E), Ivory), Dye(Color(0xFF2E7A4C), Ivory), Dye(Color(0xFFE0A526), Ink), Dye(Color(0xFF2C5E9E), Ivory)),
    cell = Ivory, line = Color(0x381F1B16), thread = Ivory, ink = Ink, mark = Color(0xFF6E655A),
)

private val DarkBoard = BoardColors(
    dyes = listOf(Dye(Color(0xFFC04A41), Ivory), Dye(Color(0xFF38875A), Ivory), Dye(Color(0xFFDDA83A), Ink), Dye(Color(0xFF4477B8), Ivory)),
    cell = Color(0xFF262421), line = Color(0x38EFE9DE), thread = Ivory, ink = Color(0xFF161513), mark = Color(0xFFAAA398),
)

val LocalBoardColors = staticCompositionLocalOf { LightBoard }
val LocalBoardTheme = staticCompositionLocalOf { BoardThemes.CLASSIC }

/** Line heights leave room for Devanagari signs above and below the line. */
private fun text(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val LudoTypography = Typography(
    headlineSmall = text(24, 34, FontWeight.Medium),
    titleLarge = text(20, 30, FontWeight.Medium),
    titleMedium = text(18, 27, FontWeight.Medium),
    titleSmall = text(14, 21, FontWeight.Medium),
    bodyLarge = text(16, 25),
    bodyMedium = text(14, 21),
    bodySmall = text(12, 18),
    labelLarge = text(16, 24, FontWeight.Medium),
    labelMedium = text(12, 18, FontWeight.Medium),
)

private val LudoShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(12.dp),
)

@Composable
fun LudoTheme(boardTheme: BoardTheme = BoardThemes.CLASSIC, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(
        LocalBoardTheme provides boardTheme,
        LocalBoardColors provides boardTheme.colors,
    ) {
        MaterialTheme(if (dark) Dark else Light, shapes = LudoShapes, typography = LudoTypography, content = content)
    }
}
