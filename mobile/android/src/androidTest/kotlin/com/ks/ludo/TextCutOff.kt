package com.ks.ludo

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer

/**
 * Why a text on the screen lost some of itself, or null when it did not: more lines than allowed, an ellipsis, a
 * word broken in the middle, or a box ([shownWidth], from the node's bounds) narrower than the text.
 *
 * Read through semantics, a text's layout result is not reliable: `hasVisualOverflow` is true for every text
 * narrower than its room (241 px of text in 912 px of room, one line), and the line count and the line extents can
 * belong to another pass (one line and a third of the height for a word that the text node broke into three).
 * So the text is laid out again here, from the same input (text, style, constraints), and that layout is measured.
 * A line that never wraps (a name that shrinks to its room) is the exception: the input does not hold the size it
 * shrank to, so its own layout is asked whether the whole text is in it.
 */
internal fun TextLayoutResult.cutOff(shownWidth: Float): String? {
    val input = layoutInput
    if (!input.softWrap) {
        return when {
            isLineEllipsized(0) || getLineEnd(0, visibleEnd = true) < input.text.length -> "ellipsis"
            shownWidth < size.width - 1 -> "shown $shownWidth px wide, the text is ${size.width}"
            else -> null
        }
    }
    val again = TextMeasurer(input.fontFamilyResolver, input.density, input.layoutDirection)
        .measure(
            text = input.text,
            style = input.style,
            overflow = input.overflow,
            softWrap = input.softWrap,
            maxLines = input.maxLines,
            placeholders = input.placeholders,
            constraints = input.constraints,
            layoutDirection = input.layoutDirection,
            density = input.density,
            fontFamilyResolver = input.fontFamilyResolver,
            skipCache = true,
        )
    val words = input.text.text.split(' ', '\n').count { it.isNotEmpty() }
    return when {
        again.didOverflowHeight -> "more lines than allowed or than the height holds"
        (0 until again.lineCount).any { again.isLineEllipsized(it) } -> "ellipsis"
        again.lineCount > words && again.lineCount > 1 -> "${again.lineCount} lines for $words words: a word is broken"
        shownWidth < size.width - 1 -> "shown $shownWidth px wide, the text is ${size.width}"
        else -> null
    }
}
