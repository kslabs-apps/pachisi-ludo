package com.ks.ludo.ui

import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.content.edit
import com.ks.ludo.R
import com.ks.ludo.engine.LudoColor

/** How the die looks. Every look is a drawing of the same fair roll. */
enum class DiceLook(val id: String, val nameRes: Int, val flat: Boolean, val coloured: Boolean = true) {
    CLASSIC("classic", R.string.dice_classic, flat = true, coloured = false),
    PLAIN("plain", R.string.dice_plain, flat = true),
    NUMBER("number", R.string.dice_number, flat = true),
    HINDI("hindi", R.string.dice_hindi, flat = true),
    FLOWER("flower", R.string.dice_flower, flat = true),
    OUTLINE("outline", R.string.dice_outline, flat = true),
    SOLID("solid", R.string.dice_solid, flat = false),
    GLASS("glass", R.string.dice_glass, flat = false),
    NEON("neon", R.string.dice_neon, flat = false);

    companion object {
        fun fromId(id: String?): DiceLook = entries.find { it.id == id } ?: CLASSIC
    }
}

/** The die's colour; without a [fixed] one it follows the board or the player whose turn it is. */
enum class DiceColor(val id: String, val nameRes: Int, val fixed: Color? = null) {
    BOARD("board", R.string.dice_color_board),
    PLAYER("player", R.string.dice_color_player),
    RED("red", R.string.color_red, Color(0xFFC43A31)),
    GREEN("green", R.string.color_green, Color(0xFF2A7F4B)),
    YELLOW("yellow", R.string.color_yellow, Color(0xFFEEB526)),
    BLUE("blue", R.string.color_blue, Color(0xFF2566B0)),
    WHITE("white", R.string.color_white, Color(0xFFFBF7EC)),
    BLACK("black", R.string.color_black, Color(0xFF26262B)),
    PURPLE("purple", R.string.color_purple, Color(0xFF7A3FA8)),
    PINK("pink", R.string.color_pink, Color(0xFFE0588F)),
    ORANGE("orange", R.string.color_orange, Color(0xFFE8762C)),
    TEAL("teal", R.string.color_teal, Color(0xFF0F8A80)),
    MAROON("maroon", R.string.color_maroon, Color(0xFF7A1F35));

    fun on(theme: BoardTheme, turn: LudoColor): Color = fixed ?: if (this == PLAYER) theme.colors[turn].fill else theme.boardRim

    companion object {
        fun fromId(id: String?): DiceColor = entries.find { it.id == id } ?: BOARD
    }
}

/** The die the player chose, kept on the phone (defaults: Classic, in the board's colour). */
class DicePreference(private val prefs: SharedPreferences) {
    var look: DiceLook by mutableStateOf(DiceLook.fromId(prefs.getString(KEY_LOOK, null)))
        private set

    var color: DiceColor by mutableStateOf(DiceColor.fromId(prefs.getString(KEY_COLOR, null)))
        private set

    fun choose(look: DiceLook) {
        this.look = look
        prefs.edit { putString(KEY_LOOK, look.id) }
    }

    fun choose(color: DiceColor) {
        this.color = color
        prefs.edit { putString(KEY_COLOR, color.id) }
    }

    companion object {
        const val KEY_LOOK = "dice_look"
        const val KEY_COLOR = "dice_color"
    }
}

val LocalDice = staticCompositionLocalOf<DicePreference> { error("no dice") }

internal val DieNight = Color(0xFF14141C)
internal val DieInk = Color(0xFF1D1B16)
private fun contrast(a: Color, b: Color): Float {
    val (x, y) = a.luminance() to b.luminance()
    return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f)
}

/** What is drawn on [face]: white or ink, whichever is seen better. */
internal fun dieInk(face: Color): Color = if (contrast(Color.White, face) >= contrast(DieInk, face) * 0.62f) Color.White else DieInk

/** [color], darker until it can be read on white paper. */
internal fun onPaper(color: Color): Color {
    var ink = color
    while (contrast(ink, Color.White) < 3.6f) ink = darken(ink, 0.08f)
    return ink
}

/** Glow has to be light: a dark colour glows paler. */
internal fun glowing(color: Color): Color {
    var glow = color
    while (contrast(glow, DieNight) < 4f) glow = lighten(glow, 0.1f)
    return glow
}

/** The face a flat die shows at [progress] of the throw: a few go by, [pips] at the end. */
internal fun flatFace(pips: Int, progress: Float): Int {
    if (progress >= FLAT_SETTLES) return pips
    val left = ((FLAT_SETTLES - progress.coerceAtLeast(0f)) * 17f).toInt() + 1
    return (pips - 1 + left * 5) % 6 + 1
}

private const val FLAT_SETTLES = 0.8f
