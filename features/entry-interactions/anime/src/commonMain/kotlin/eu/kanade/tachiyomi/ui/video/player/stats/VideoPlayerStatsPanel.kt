package eu.kanade.tachiyomi.ui.video.player.stats

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Close
import app.katari.icons.materialsymbols.rounded.ContentCopy
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.drawingStyle
import app.katari.presentation.kit.surface.OverlayReadout
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import app.katari.presentation.kit.window.currentWindowLayout
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The stats for nerds over the picture: a [line][lines] for each figure, the names in a column of their own. Copy and
 * Close come and go with the player's controls ([controls]), so the panel left up while watching is figures alone. In a
 * short window they are beside the lines, which need the height between the controls. The last lines stay out where
 * even that is too little, as on a small phone, until the controls hide.
 */
@Composable
internal fun VideoPlayerStatsPanel(
    lines: List<VideoPlayerStatsLine>,
    controls: Boolean,
    onCopy: (label: String, text: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = stringResource(MR.strings.playback_stats)
    OverlayReadout(modifier = modifier) {
        val text = lines.map { stringResource(MR.strings.name_value, it.name, it.value) }.joinToString("\n")
        val buttons = @Composable {
            IconButton(
                icon = MaterialSymbols.Rounded.ContentCopy,
                contentDescription = stringResource(MR.strings.action_copy),
                onClick = { onCopy(title, text) },
                modifier = Modifier.mediaControl(),
            )
            IconButton(
                icon = MaterialSymbols.Rounded.Close,
                contentDescription = stringResource(MR.strings.action_close),
                onClick = onClose,
                modifier = Modifier.mediaControl(),
            )
        }
        val fade = KatariTheme.motion.fade<Float>()
        val resize = KatariTheme.motion.move<IntSize>()
        if (currentWindowLayout().isShort) {
            Row {
                StatsLines(lines, modifier = Modifier.weight(1f, fill = false).padding(PanelPadding))
                AnimatedVisibility(
                    visible = controls,
                    enter = expandHorizontally(resize) + fadeIn(fade),
                    exit = shrinkHorizontally(resize) + fadeOut(fade),
                ) {
                    Column { buttons() }
                }
            }
        } else {
            Column(modifier = Modifier.padding(PanelPadding)) {
                AnimatedVisibility(
                    visible = controls,
                    enter = expandVertically(resize) + fadeIn(fade),
                    exit = shrinkVertically(resize) + fadeOut(fade),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, role = TextRole.Label, modifier = Modifier.padding(end = KatariTheme.spacing.m))
                        buttons()
                    }
                }
                StatsLines(lines)
            }
        }
    }
}

private val PanelPadding: PaddingValues
    @Composable get() = PaddingValues(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s)

@Composable
private fun StatsLines(lines: List<VideoPlayerStatsLine>, modifier: Modifier = Modifier) {
    val names = lines.map { it.name }
    val measurer = rememberTextMeasurer()
    val style = TextRole.Caption.drawingStyle
    val density = LocalDensity.current
    val namesWidth = remember(names, measurer, style, density) {
        with(density) { names.maxOf { measurer.measure(it, style).size.width }.toDp() }
    }
    // One column holds only the lines that fit its height whole
    FlowColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.xxs),
        maxLines = 1,
    ) {
        lines.forEach { line ->
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            ) {
                Text(
                    line.name,
                    modifier = Modifier.width(namesWidth),
                    role = TextRole.Caption,
                    tone = ContentTone.OnMediaVariant,
                    softWrap = false,
                )
                if (line.history != null) {
                    StatsGraph(line.history, modifier = Modifier.align(Alignment.CenterVertically))
                }
                Text(line.value, role = TextRole.Caption)
            }
        }
    }
}

/**
 * How a figure went over the last minute, from nothing up to its highest, the newest reading at the end. A line along
 * the bottom shows the whole minute from the start, while the readings have yet to fill it.
 */
@Composable
private fun StatsGraph(history: List<Float>, modifier: Modifier = Modifier) {
    val color = KatariTheme.chart.series
    val area = KatariTheme.chart.seriesMuted(color)
    Canvas(modifier = modifier.size(VideoPlayerStatsMetrics.graphWidth, VideoPlayerStatsMetrics.graphHeight)) {
        val stroke = VideoPlayerStatsMetrics.graphLine.toPx()
        val bottom = size.height - stroke / 2
        drawLine(area, Offset(0f, bottom), Offset(size.width, bottom), stroke)
        if (history.size < 2) return@Canvas
        val top = history.max().coerceAtLeast(1f)
        val step = size.width / (HISTORY_READINGS - 1)
        val startX = size.width - step * (history.size - 1)
        val line = Path()
        history.forEachIndexed { index, value ->
            val x = startX + step * index
            val y = bottom - value / top * (size.height - stroke)
            if (index == 0) line.moveTo(x, y) else line.lineTo(x, y)
        }
        val under = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(startX, size.height)
            close()
        }
        drawPath(under, area)
        drawPath(line, color, style = Stroke(stroke, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
