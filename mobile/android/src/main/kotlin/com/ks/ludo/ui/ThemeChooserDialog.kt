package com.ks.ludo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ks.ludo.R
import com.ks.ludo.engine.Board
import com.ks.ludo.engine.LudoColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Free, ad-free board & background chooser (Spec 18 §2b & §2c).
 * Shows a live miniature board preview layered on the selected background, left/right cycling with
 * full TV D-pad support, background selector, and a responsive swatch grid for all entries.
 * Safe to open and change live in the middle of a game.
 */
@Composable
fun ThemeChooserDialog(
    preference: BoardThemePreference,
    onOpenDice: () -> Unit,
    onDismiss: () -> Unit,
) {
    val selectedBoard = preference.current
    val bgMode = preference.backgroundMode
    val resolvedBg = BoardThemes.resolveBackground(selectedBoard, bgMode)
    val index = BoardThemes.indexOf(selectedBoard)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.56f))
                .safeDrawingPadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val low = maxHeight < 480.dp
            val wide = maxWidth > (if (low) 480.dp else 720.dp) && maxWidth > maxHeight
            // Upright, all the small boards are in sight at once: the preview gives way, and where even that is
            // not enough they stand in one row that goes on to the side.
            val inner = minOf(maxWidth, 560.dp) - 32.dp
            val perRow = ((inner + SWATCH_GAP) / (SWATCH + SWATCH_GAP)).toInt().coerceAtLeast(1)
            val rows = (BoardThemes.all.size + perRow - 1) / perRow
            val room = maxHeight - 238.dp - 110.dp * LocalDensity.current.fontScale
            val underGrid = room - (SWATCH + SWATCH_GAP) * rows
            val oneRow = if (wide) low else underGrid < SMALLEST_PREVIEW
            val preview = minOf(inner * 0.86f, 340.dp, maxOf(if (oneRow) room - SWATCH else underGrid, 120.dp))
            val lowPreview = minOf(maxHeight - 24.dp, 260.dp)
            Surface(
                modifier = Modifier
                    .widthIn(min = 280.dp, max = if (wide) 980.dp else 560.dp)
                    .heightIn(max = maxHeight)
                    .testTag("theme-chooser"),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                if (wide) {
                    Row(
                        Modifier.padding(if (low) 12.dp else 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(if (low) 16.dp else 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BoardThemePreview(
                            theme = selectedBoard,
                            bg = resolvedBg,
                            modifier = if (low) Modifier.size(lowPreview) else Modifier.weight(1f).aspectRatio(1f).heightIn(max = 460.dp),
                        )
                        Column(Modifier.weight(1.1f)) {
                            val scroll = rememberScrollState()
                            Column(
                                Modifier.weight(1f, fill = false).fadingEdges(scroll).verticalScroll(scroll),
                                verticalArrangement = Arrangement.spacedBy(if (low) 8.dp else 12.dp),
                            ) {
                                ChooserControls(selectedBoard, index, bgMode, preference, showTitle = !low, oneRow = oneRow, picturesFirst = low)
                            }
                            Done(Modifier.padding(top = if (low) 8.dp else 12.dp), onOpenDice, onDismiss)
                        }
                    }
                } else {
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        val scroll = rememberScrollState()
                        Column(
                            Modifier.weight(1f, fill = false).fadingEdges(scroll).verticalScroll(scroll).padding(vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                stringResource(R.string.board_choose),
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.fillMaxWidth().semantics { heading() },
                                textAlign = TextAlign.Center,
                            )
                            BoardThemePreview(
                                theme = selectedBoard,
                                bg = resolvedBg,
                                modifier = Modifier.size(preview),
                            )
                            ChooserControls(selectedBoard, index, bgMode, preference, showTitle = false, oneRow = oneRow)
                        }
                        // Always in sight; the pictures scroll above it.
                        HorizontalDivider()
                        Done(Modifier.padding(vertical = 10.dp), onOpenDice, onDismiss)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChooserControls(
    selectedBoard: BoardTheme,
    index: Int,
    bgMode: BoardBgMode,
    preference: BoardThemePreference,
    showTitle: Boolean = true,
    oneRow: Boolean = false,
    picturesFirst: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    if (showTitle) {
        Text(
            stringResource(R.string.board_choose),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
    }
    if (picturesFirst) {
        // On a low screen the pictures are what must be in sight; the rest scrolls under them.
        BoardPictures(selectedBoard, preference, oneRow)
    } else {
        Text(
            stringResource(R.string.board_any_time),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
        )
    }

    // Large left/right cycling row with theme name & position count. With a remote or a keyboard, left and right
    // change the board only while this row has the focus; up and down leave it (LD-006).
    val nextButton = remember { FocusRequester() }
    val firstBackground = remember { FocusRequester() }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(inputMode) { runCatching { nextButton.requestFocus() } }
    Row(
        Modifier.fillMaxWidth().onPreviewKeyEvent { event ->
            val delta = when (event.key) {
                Key.DirectionLeft -> -1
                Key.DirectionRight -> 1
                else -> return@onPreviewKeyEvent false
            }
            if (event.type == KeyEventType.KeyDown) preference.setBoard(BoardThemes.step(preference.current, delta))
            true
        },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val prevDesc = stringResource(R.string.board_prev)
        OutlinedButton(
            onClick = { preference.setBoard(BoardThemes.step(selectedBoard, -1)) },
            modifier = Modifier.focusProperties { down = firstBackground }.heightIn(min = 48.dp).testTag("theme-prev")
                .semantics { contentDescription = prevDesc },
            shape = MaterialTheme.shapes.small,
        ) { Text("‹", style = MaterialTheme.typography.titleLarge) }

        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(selectedBoard.nameRes),
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.testTag("theme-selected-name").semantics { liveRegion = LiveRegionMode.Polite },
            )
            Text(
                "${index + 1} / ${BoardThemes.all.size}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }

        val nextDesc = stringResource(R.string.board_next)
        OutlinedButton(
            onClick = { preference.setBoard(BoardThemes.step(selectedBoard, +1)) },
            modifier = Modifier.focusRequester(nextButton).focusProperties { down = firstBackground }.heightIn(min = 48.dp).testTag("theme-next")
                .semantics { contentDescription = nextDesc },
            shape = MaterialTheme.shapes.small,
        ) { Text("›", style = MaterialTheme.typography.titleLarge) }
    }

    // Background selector: Matches the board / Cloth / Wood.
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        // On a low screen the three choices need the room of their title.
        val title = stringResource(R.string.board_bg_title)
        if (!picturesFirst) Text(title, style = MaterialTheme.typography.titleSmall, color = scheme.onSurfaceVariant)
        FlowRow(
            Modifier.fillMaxWidth().then(if (picturesFirst) Modifier.semantics { contentDescription = title } else Modifier),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            BgChoice(BoardBgMode.MATCH_BOARD, R.string.board_bg_match, bgMode, preference::setBackground, Modifier.focusRequester(firstBackground))
            BgChoice(BoardBgMode.CLOTH, R.string.board_bg_cloth, bgMode, preference::setBackground)
            BgChoice(BoardBgMode.WOOD, R.string.board_bg_wood, bgMode, preference::setBackground)
        }
    }

    if (!picturesFirst) BoardPictures(selectedBoard, preference, oneRow)
}

/** A small picture of every board, to jump to it. */
@Composable
private fun BoardPictures(selectedBoard: BoardTheme, preference: BoardThemePreference, oneRow: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val index = BoardThemes.indexOf(selectedBoard)
    val swatches = @Composable {
        for (entry in BoardThemes.all) {
            val isChosen = entry.id == selectedBoard.id
            val entryName = stringResource(entry.nameRes)
            var focused by remember { mutableStateOf(false) }
            Surface(
                modifier = Modifier
                    .size(SWATCH)
                    .clip(RoundedCornerShape(10.dp))
                    .onFocusChanged { focused = it.isFocused }
                    .clickable(role = Role.Button) { preference.setBoard(entry) }
                    .semantics {
                        contentDescription = entryName
                        selected = isChosen
                    }
                    .testTag("theme-swatch-${entry.id}"),
                shape = RoundedCornerShape(10.dp),
                border = when {
                    focused -> BorderStroke(4.dp, scheme.tertiary)
                    isChosen -> BorderStroke(3.dp, scheme.primary)
                    else -> BorderStroke(1.dp, scheme.outlineVariant)
                },
                // A pale gap inside the frame: a green frame alone is lost on a green board.
                color = if (isChosen || focused) scheme.surface else entry.bgBase,
            ) {
                BoardMiniature(entry, Modifier.fillMaxSize().padding(if (isChosen || focused) 7.dp else 3.dp))
            }
        }
    }
    val gap = Arrangement.spacedBy(SWATCH_GAP)
    if (oneRow) {
        val along = rememberScrollState()
        val step = with(LocalDensity.current) { (SWATCH + SWATCH_GAP).toPx() }
        // The chosen board stays in sight, with a neighbour on each side; the row stops where a picture begins.
        LaunchedEffect(index, along.maxValue) {
            if (along.maxValue != Int.MAX_VALUE) along.animateScrollTo(((index - 1) * step).toInt().coerceIn(0, along.maxValue))
        }
        Row(Modifier.fillMaxWidth().fadingEdges(along, sideways = true).horizontalScroll(along), horizontalArrangement = gap) { swatches() }
    } else {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = gap, verticalArrangement = gap) { swatches() }
    }
}

private val SWATCH = 56.dp
private val SWATCH_GAP = 8.dp

/** A preview smaller than this says too little about a board. */
private val SMALLEST_PREVIEW = 180.dp

@Composable
private fun Done(modifier: Modifier, onOpenDice: () -> Unit, onDismiss: () -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = onOpenDice, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("theme-dice")) {
            Text(stringResource(R.string.dice_title))
        }
        Button(onClick = onDismiss, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1.6f).heightIn(min = 48.dp).testTag("theme-done")) {
            Text(stringResource(R.string.board_done))
        }
    }
}

@Composable
private fun BgChoice(mode: BoardBgMode, labelRes: Int, current: BoardBgMode, onSelect: (BoardBgMode) -> Unit, modifier: Modifier = Modifier) {
    Choice(
        text = stringResource(labelRes),
        selected = mode == current,
        onClick = { onSelect(mode) },
        modifier = modifier.testTag("bg-${mode.id}"),
    )
}

/** Miniature live preview layering the baked board bitmap onto the chosen repeating background. */
@Composable
fun BoardThemePreview(theme: BoardTheme, bg: ResolvedBackground, modifier: Modifier = Modifier) {
    Box(
        modifier
            .clip(MaterialTheme.shapes.large)
            .background(bg.base),
        contentAlignment = Alignment.Center,
    ) {
        ThemeBackground(bg, Modifier.fillMaxSize())
        BoardPicture(theme, Modifier.fillMaxSize().padding(8.dp))
    }
}

/** The board of [theme] with a few tokens on it, drawn once off the main thread at [bakePx]. */
@Composable
fun BoardPicture(theme: BoardTheme, modifier: Modifier = Modifier, bakePx: Int = 512) {
    var boardBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var drawn by remember { mutableStateOf(theme) }
    var drawnPx by remember { mutableIntStateOf(0) }
    val covered = LocalCovered.current
    LaunchedEffect(theme.id, bakePx, covered) {
        if (boardBitmap != null && (covered || (drawn.id == theme.id && drawnPx == bakePx))) return@LaunchedEffect
        if (boardBitmap != null) delay(BAKE_WAIT_MILLIS)
        boardBitmap = withContext(Dispatchers.Default) { bakeBoardBitmap(theme, bakePx).asImageBitmap() }
        drawn = theme
        drawnPx = bakePx
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        val image = boardBitmap ?: return@Box
        Image(bitmap = image, contentDescription = stringResource(theme.nameRes), modifier = Modifier.fillMaxSize().aspectRatio(1f))
        Canvas(Modifier.fillMaxSize().aspectRatio(1f)) {
            // The same frame as the baked board.
            val pad = Offset(size.width, size.width) * FRAME_INSET_FRACTION
            val unit = (size.width - pad.x * 2f) / Board.SIZE
            drawLifelikeToken(LudoColor.RED, pad + yardSpot(LudoColor.RED, 0, drawn.layout.inwards) * unit, unit * 0.62f, drawn)
            drawLifelikeToken(LudoColor.GREEN, pad + yardSpot(LudoColor.GREEN, 0, drawn.layout.inwards) * unit, unit * 0.62f, drawn)
            drawLifelikeToken(LudoColor.YELLOW, pad + yardSpot(LudoColor.YELLOW, 0, drawn.layout.inwards) * unit, unit * 0.62f, drawn)
            drawLifelikeToken(LudoColor.BLUE, pad + yardSpot(LudoColor.BLUE, 0, drawn.layout.inwards) * unit, unit * 0.62f, drawn)
            drawLifelikeToken(LudoColor.RED, pad + Offset(3.5f, 6.5f) * unit, unit * 0.56f, drawn)
            drawLifelikeToken(LudoColor.GREEN, pad + Offset(8.5f, 3.5f) * unit, unit * 0.56f, drawn)
        }
    }
}

/** Small pictures, drawn once; two at a time, so that many of them do not hold up the game. */
private val miniatures = java.util.concurrent.ConcurrentHashMap<String, ImageBitmap>()
private val miniaturist = Dispatchers.Default.limitedParallelism(2)
private const val MINIATURE_PX = 144

/** The board itself, small enough for a button. */
@Composable
fun BoardMiniature(theme: BoardTheme, modifier: Modifier = Modifier) {
    val picture by produceState(miniatures[theme.id], theme.id) {
        value = miniatures[theme.id] ?: withContext(miniaturist) {
            miniatures.getOrPut(theme.id) { bakeBoardBitmap(theme, MINIATURE_PX).asImageBitmap() }
        }
    }
    Canvas(modifier) {
        val side = size.minDimension.toInt()
        picture?.let { drawImage(it, dstOffset = IntOffset(((size.width - side) / 2).toInt(), ((size.height - side) / 2).toInt()), dstSize = IntSize(side, side), filterQuality = FilterQuality.High) }
    }
}

/** Compact inline chip showing the active board on Setup & Settings. */
@Composable
fun BoardSwatchDot(theme: BoardTheme, modifier: Modifier = Modifier) = BoardMiniature(theme, modifier.clip(RoundedCornerShape(4.dp)).background(theme.bgBase))
