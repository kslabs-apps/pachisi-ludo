package com.ks.ludo.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ks.ludo.engine.LudoColor

/**
 * Draws one lifelike token with directional shadow, rim light, specular highlight,
 * and the player's own colour-independent symbol. Dispatches on [BoardTheme.tokenStyle].
 */
fun DrawScope.drawLifelikeToken(
    color: LudoColor,
    center: Offset,
    radius: Float,
    theme: BoardTheme,
    lift: Float = 0f,
    alpha: Float = 1f,
) {
    val dye = theme.colors[color]
    val scale = 1f + lift * 0.26f
    val r = radius * scale
    val shadowShift = Offset(r * (0.14f + lift * 0.28f), r * (0.22f + lift * 0.55f))
    val drawnAt = center - Offset(0f, r * lift * 0.72f)

    // Grounded contact shadow.
    drawOval(
        color = Color.Black.copy(alpha = (0.30f - lift * 0.12f).coerceAtLeast(0.10f) * alpha),
        topLeft = center + shadowShift - Offset(r * 0.92f, r * 0.55f),
        size = Size(r * 1.84f, r * 1.1f),
    )

    when (theme.tokenStyle) {
        TokenStyle.UPRIGHT_PIN -> drawUprightPin(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.MARBLE -> drawGlassMarble(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BUTTON -> drawStitchedButton(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BAUBLE -> drawBauble(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BALLOON -> drawBalloon(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.SHIP -> drawSpaceship(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.BOAT -> drawWoodenBoat(color, drawnAt, r, dye, theme, alpha)
        TokenStyle.LOTUS_DISC, TokenStyle.SWEET, TokenStyle.SEED, TokenStyle.PEBBLE -> drawShadedDisc(color, drawnAt, r, dye, theme, alpha)
    }
}

private fun DrawScope.drawUprightPin(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    // Tall pin body standing proud above the cell with bright rim highlight.
    val head = center - Offset(0f, r * 0.42f)
    val base = center + Offset(0f, r * 0.18f)
    drawCircle(theme.colors.ink.copy(alpha = alpha), r * 0.88f, base)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.3f).copy(alpha = alpha), darken(dye.fill, 0.25f).copy(alpha = alpha)), base - Offset(r * 0.2f, r * 0.2f), r * 1.1f),
        r * 0.78f, base,
    )
    // Tapered stem into head.
    val pinBody = Path().apply {
        moveTo(base.x - r * 0.66f, base.y)
        lineTo(head.x - r * 0.56f, head.y)
        lineTo(head.x + r * 0.56f, head.y)
        lineTo(base.x + r * 0.66f, base.y)
        close()
    }
    drawPath(pinBody, Brush.horizontalGradient(listOf(darken(dye.fill, 0.18f).copy(alpha = alpha), lighten(dye.fill, 0.24f).copy(alpha = alpha), darken(dye.fill, 0.24f).copy(alpha = alpha)), head.x - r * 0.7f, head.x + r * 0.7f))
    // Crisp top rim + glossy head.
    drawCircle(Color.White.copy(alpha = 0.92f * alpha), r * 0.72f, head)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.35f).copy(alpha = alpha), darken(dye.fill, 0.16f).copy(alpha = alpha)), head - Offset(r * 0.22f, r * 0.24f), r * 0.9f),
        r * 0.60f, head,
    )
    drawSymbol(color, head, r * 0.31f, dye.on.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = 0.52f * alpha), r * 0.16f, head - Offset(r * 0.22f, r * 0.25f))
}

private fun DrawScope.drawGlassMarble(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawCircle(theme.colors.ink.copy(alpha = 0.6f * alpha), r, center)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.45f).copy(alpha = alpha), dye.fill.copy(alpha = alpha), darken(dye.fill, 0.38f).copy(alpha = alpha)), center - Offset(r * 0.28f, r * 0.3f), r * 1.3f),
        r * 0.92f, center,
    )
    drawSymbol(color, center, r * 0.38f, dye.on.copy(alpha = 0.85f * alpha))
    drawCircle(Color.White.copy(alpha = 0.85f * alpha), r * 0.21f, center - Offset(r * 0.28f, r * 0.30f))
}

private fun DrawScope.drawStitchedButton(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawCircle(theme.colors.ink.copy(alpha = alpha), r, center)
    drawCircle(lighten(dye.fill, 0.12f).copy(alpha = alpha), r * 0.9f, center)
    drawCircle(theme.colors.thread.copy(alpha = 0.85f * alpha), r * 0.72f, center, style = Stroke(width = r * 0.10f))
    drawCircle(darken(dye.fill, 0.08f).copy(alpha = alpha), r * 0.62f, center)
    drawSymbol(color, center, r * 0.34f, dye.on.copy(alpha = alpha))
}

private fun DrawScope.drawBauble(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawRect(theme.cornerOrnament.copy(alpha = alpha), center - Offset(r * 0.22f, r * 1.15f), Size(r * 0.44f, r * 0.32f))
    drawGlassMarble(color, center, r * 0.95f, dye, theme, alpha)
}

private fun DrawScope.drawBalloon(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    val body = center - Offset(0f, r * 0.25f)
    drawLine(theme.colors.thread.copy(alpha = 0.85f * alpha), body + Offset(0f, r * 0.7f), center + Offset(0f, r * 0.45f), strokeWidth = (r * 0.1f).coerceAtLeast(1.2f))
    drawOval(theme.colors.ink.copy(alpha = 0.75f * alpha), body - Offset(r * 0.86f, r * 0.98f), Size(r * 1.72f, r * 1.96f))
    drawOval(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.38f).copy(alpha = alpha), darken(dye.fill, 0.18f).copy(alpha = alpha)), body - Offset(r * 0.25f, r * 0.3f), r * 1.4f),
        body - Offset(r * 0.78f, r * 0.9f), Size(r * 1.56f, r * 1.8f),
    )
    drawSymbol(color, body, r * 0.34f, dye.on.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = 0.65f * alpha), r * 0.18f, body - Offset(r * 0.24f, r * 0.32f))
}

private fun DrawScope.drawSpaceship(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawOval(theme.colors.ink.copy(alpha = 0.9f * alpha), center - Offset(r * 1.05f, r * 0.56f), Size(r * 2.1f, r * 1.12f))
    drawOval(lighten(dye.fill, 0.18f).copy(alpha = alpha), center - Offset(r * 0.96f, r * 0.48f), Size(r * 1.92f, r * 0.96f))
    val dome = center - Offset(0f, r * 0.28f)
    drawCircle(Color.White.copy(alpha = 0.92f * alpha), r * 0.62f, dome)
    drawCircle(dye.fill.copy(alpha = alpha), r * 0.52f, dome)
    drawSymbol(color, dome, r * 0.28f, dye.on.copy(alpha = alpha))
}

private fun DrawScope.drawWoodenBoat(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    val hull = Path().apply {
        moveTo(center.x - r * 0.92f, center.y)
        lineTo(center.x + r * 0.92f, center.y)
        lineTo(center.x + r * 0.62f, center.y + r * 0.56f)
        lineTo(center.x - r * 0.62f, center.y + r * 0.56f)
        close()
    }
    drawPath(hull, darken(dye.fill, 0.22f).copy(alpha = alpha))
    val sail = Path().apply {
        moveTo(center.x - r * 0.08f, center.y - r * 0.98f)
        lineTo(center.x + r * 0.68f, center.y - r * 0.06f)
        lineTo(center.x - r * 0.08f, center.y - r * 0.06f)
        close()
    }
    drawPath(sail, Color.White.copy(alpha = 0.95f * alpha))
    drawSymbol(color, center + Offset(0f, r * 0.26f), r * 0.26f, dye.on.copy(alpha = alpha))
}

private fun DrawScope.drawShadedDisc(color: LudoColor, center: Offset, r: Float, dye: Dye, theme: BoardTheme, alpha: Float) {
    drawCircle(theme.colors.ink.copy(alpha = alpha), r, center)
    drawCircle(theme.colors.thread.copy(alpha = 0.94f * alpha), r * 0.90f, center)
    drawCircle(
        Brush.radialGradient(listOf(lighten(dye.fill, 0.30f).copy(alpha = alpha), darken(dye.fill, 0.16f).copy(alpha = alpha)), center - Offset(r * 0.2f, r * 0.2f), r * 1.05f),
        r * 0.78f, center,
    )
    drawSymbol(color, center, r * 0.39f, dye.on.copy(alpha = alpha))
    drawCircle(Color.White.copy(alpha = 0.42f * alpha), r * 0.15f, center - Offset(r * 0.22f, r * 0.24f))
}
