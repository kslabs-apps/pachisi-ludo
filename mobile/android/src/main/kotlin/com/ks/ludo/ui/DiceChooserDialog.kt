package com.ks.ludo.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ks.ludo.R
import com.ks.ludo.engine.LudoColor
import kotlinx.coroutines.launch
import kotlin.random.Random

/** Choose the die: its look, then its colour. What is chosen counts at once, also in the middle of a game. */
@Composable
fun DiceChooserDialog(board: BoardThemePreference, onDismiss: () -> Unit) {
    val dice = LocalDice.current
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.56f)).safeDrawingPadding().padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val wide = maxWidth >= 480.dp && maxWidth > maxHeight
            val low = maxHeight < 480.dp
            val previewSide = if (maxHeight < 700.dp) 104.dp else 156.dp
            Surface(
                modifier = Modifier.widthIn(min = 280.dp, max = if (wide) 940.dp else 560.dp).heightIn(max = maxHeight).testTag("dice-chooser"),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                if (wide) {
                    Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.width(if (low) 168.dp else 260.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Title()
                            Preview(dice, board, if (low) 120.dp else 220.dp)
                        }
                        Column(Modifier.weight(1f)) {
                            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) { Looks(dice, board) }
                            Done(Modifier.padding(top = 12.dp), onDismiss)
                        }
                    }
                } else {
                    Column(Modifier.padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        // The die stays in sight while the looks scroll under it.
                        Column(Modifier.padding(top = 14.dp, bottom = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Title()
                            Preview(dice, board, previewSide)
                        }
                        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { Looks(dice, board) }
                        HorizontalDivider()
                        Done(Modifier.padding(vertical = 10.dp), onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun Title() = Text(
    stringResource(R.string.dice_title), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
    modifier = Modifier.semantics { heading() },
)

/** The chosen die on the table of the chosen board; a tap rolls it, only to look at. */
@Composable
private fun Preview(dice: DicePreference, board: BoardThemePreference, side: Dp) {
    val roll = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var pips by remember { mutableIntStateOf(5) }
    var turn by remember { mutableIntStateOf(0) }
    val color = dice.color.on(board.current, LudoColor.entries[turn])
    val hint = stringResource(R.string.dice_try)
    val table = board.resolvedBackground
    Box(
        Modifier.clip(MaterialTheme.shapes.large).fillMaxWidth().heightIn(min = side + 16.dp).background(table.base)
            .clickable(role = Role.Button) {
                if (!roll.isRunning) scope.launch {
                    pips = Random.nextInt(6) + 1
                    turn = (turn + 1) % 4
                    roll.snapTo(0f)
                    roll.animateTo(1f, tween(800, easing = LinearEasing))
                }
            }
            .semantics { contentDescription = hint }.testTag("dice-preview"),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.padding(8.dp).size(side)) { drawGameDie(dice.look, color, pips, tumble = roll.value) }
    }
    Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
private fun Looks(dice: DicePreference, board: BoardThemePreference) {
    val large = LocalDensity.current.fontScale >= 1.3f
    BoxWithConstraints {
        val columns = (maxWidth / if (large) 150.dp else 104.dp).toInt().coerceIn(2, 6).let { if (it == 4 || it == 5) 3 else it }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            for (flat in listOf(true, false)) {
                Part(if (flat) R.string.dice_flat_title else R.string.dice_solid_title)
                Grid(DiceLook.entries.filter { it.flat == flat }, columns, Modifier.selectableGroup()) { look, modifier ->
                    Look(look, look == dice.look, dice.color.on(board.current, LudoColor.RED), modifier) { dice.choose(look) }
                }
            }
            Part(R.string.dice_color_title)
            if (dice.look.coloured) {
                Grid(DiceColor.entries, if (columns == 2) 1 else columns.coerceAtMost(3), Modifier.selectableGroup()) { color, modifier ->
                    Dye(color, color == dice.color, board.current, modifier) { dice.choose(color) }
                }
            } else {
                Text(stringResource(R.string.dice_classic_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Part(title: Int) = Text(
    stringResource(title), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.semantics { heading() },
)

/** A choice with a picture: the frame and a light tint show the chosen one. */
@Composable
private fun Card(chosen: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        selected = chosen,
        onClick = onClick,
        modifier = modifier.testTag(tag).semantics { role = Role.RadioButton },
        shape = MaterialTheme.shapes.medium,
        color = if (chosen) scheme.primary.copy(alpha = 0.14f).compositeOver(scheme.surface) else scheme.surface,
        contentColor = scheme.onSurface,
        border = if (chosen) BorderStroke(3.dp, scheme.primary) else BorderStroke(1.dp, scheme.outlineVariant),
        content = content,
    )
}

@Composable
private fun Look(look: DiceLook, chosen: Boolean, color: Color, modifier: Modifier, onClick: () -> Unit) = Card(chosen, "dice-${look.id}", modifier, onClick) {
    Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.size(60.dp)) { drawGameDie(look, color, 5) }
        OneLine(stringResource(look.nameRes))
    }
}

@Composable
private fun Dye(color: DiceColor, chosen: Boolean, board: BoardTheme, modifier: Modifier, onClick: () -> Unit) = Card(chosen, "dice-color-${color.id}", modifier, onClick) {
    Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 10.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        val edge = MaterialTheme.colorScheme.outline
        Canvas(Modifier.size(24.dp).clip(CircleShape)) {
            if (color == DiceColor.PLAYER) {
                for (player in LudoColor.entries) drawArc(board.colors[player].fill, 180f + 90f * player.ordinal, 90f, useCenter = true)
            } else {
                val fill = color.on(board, LudoColor.RED)
                drawCircle(fill)
                if (fill.luminance() > 0.8f || fill.luminance() < 0.03f) drawCircle(edge, size.minDimension / 2 - 0.5.dp.toPx(), style = androidx.compose.ui.graphics.drawscope.Stroke(1.dp.toPx()))
            }
        }
        // Two words may take two lines.
        Text(stringResource(color.nameRes), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun OneLine(text: String) {
    val style = MaterialTheme.typography.bodyMedium
    Text(text, style = style, textAlign = TextAlign.Center, autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp), maxLines = 1, softWrap = false)
}

@Composable
private fun Done(modifier: Modifier, onDismiss: () -> Unit) {
    Button(onClick = onDismiss, shape = MaterialTheme.shapes.small, modifier = modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("dice-done")) {
        Text(stringResource(R.string.board_done))
    }
}
