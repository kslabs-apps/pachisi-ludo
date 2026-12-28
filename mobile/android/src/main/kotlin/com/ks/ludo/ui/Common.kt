package com.ks.ludo.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ks.ludo.R

@Composable
fun TopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(painterResource(R.drawable.ic_back), stringResource(R.string.common_back)) }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(horizontal = 4.dp).semantics { heading() })
        actions()
    }
}

/** A text a screen reader says as [spoken], where the screen shows by colour what the words leave out. */
fun Modifier.spokenAs(spoken: String): Modifier = semantics { contentDescription = spoken }

@Composable
fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 16.dp).semantics { heading() })
}

/** One of a few choices side by side; the chosen one is filled. On [oneLine] a long text gets smaller instead of wrapping. */
@Composable
fun Choice(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, oneLine: Boolean = false) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier.semantics { role = Role.RadioButton },
        shape = MaterialTheme.shapes.small,
        color = if (selected) scheme.primary else scheme.surface,
        contentColor = if (selected) scheme.onPrimary else scheme.onSurface,
        border = BorderStroke(1.dp, if (selected) scheme.primary else scheme.outlineVariant),
    ) {
        Box(
            Modifier.heightIn(min = 48.dp).padding(horizontal = if (oneLine) 4.dp else 8.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            val style = MaterialTheme.typography.bodyLarge
            if (oneLine) {
                val size = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp)
                Text(text, style = style, textAlign = TextAlign.Center, autoSize = size, maxLines = 1, softWrap = false)
            } else {
                Text(text, style = style, textAlign = TextAlign.Center)
            }
        }
    }
}

/** What scrolls fades out at an edge behind which there is more; stands before the scroll itself. */
fun Modifier.fadingEdges(scroll: ScrollState, sideways: Boolean = false): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
        drawContent()
        val edge = (if (sideways) 16.dp else 28.dp).toPx()
        val long = if (sideways) size.width else size.height
        fun fade(from: Float, to: Float) {
            val colors = listOf(Color.Transparent, Color.Black)
            val brush = if (sideways) Brush.horizontalGradient(colors, from, to) else Brush.verticalGradient(colors, from, to)
            val at = minOf(from, to)
            drawRect(brush, if (sideways) Offset(at, 0f) else Offset(0f, at), if (sideways) Size(edge, size.height) else Size(size.width, edge), blendMode = BlendMode.DstIn)
        }
        if (scroll.canScrollBackward) fade(0f, edge)
        if (scroll.canScrollForward) fade(long, long - edge)
    }

/** The frame around what belongs together in Settings. */
@Composable
fun SettingsCard(content: @Composable () -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
    }
}

/** [items] in rows of [columns], each as wide as the others; with [fill] the rows share the height they are given. */
@Composable
fun <T> Grid(items: List<T>, columns: Int, modifier: Modifier = Modifier, fill: Boolean = false, content: @Composable (T, Modifier) -> Unit) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (row in items.chunked(columns)) {
            Row(
                if (fill) Modifier.weight(1f) else Modifier.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (item in row) content(item, Modifier.weight(1f).fillMaxHeight())
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** A line that opens and closes what stands under it; [summary] says what is inside. */
@Composable
fun Expander(title: String, summary: String?, open: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurfaceVariant
    Surface(
        modifier = modifier.fillMaxWidth().semantics {
            role = Role.Button
            if (open) collapse { onChange(false); true } else expand { onChange(true); true }
        },
        onClick = { onChange(!open) },
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            if (summary != null) Text(summary, style = MaterialTheme.typography.bodyMedium, color = ink)
            Canvas(Modifier.size(12.dp).rotate(if (open) 180f else 0f)) {
                val (low, high) = size.height * 0.7f to size.height * 0.3f
                drawLine(ink, Offset(0f, high), Offset(size.width / 2, low), 2.dp.toPx(), StrokeCap.Round)
                drawLine(ink, Offset(size.width / 2, low), Offset(size.width, high), 2.dp.toPx(), StrokeCap.Round)
            }
        }
    }
}
