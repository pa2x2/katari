package eu.kanade.presentation.more.stats.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.content.drawFromStart
import app.katari.presentation.kit.content.drawingStyle
import app.katari.presentation.kit.content.fromStart
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.StatisticsMetrics

/**
 * Evenly spaced vertical bars with optional labels centered under individual bars. The [highlightIndex] bar
 * uses the full [color]; the rest are muted so the peak stands out. [showsTracks] draws every slot at its full height
 * behind its bar, for slots that are always the same, such as the hours of a day; without them an empty slot is only a
 * mark on the baseline, so that many of them don't read as bars. [description] replaces the drawing for accessibility
 * services.
 */
@Composable
fun StatisticsRhythmBars(
    values: List<Long>,
    labels: List<String?>,
    highlightIndex: Int?,
    color: Color,
    description: String,
    barAreaHeight: Dp,
    modifier: Modifier = Modifier,
    showsTracks: Boolean = true,
) {
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = TextRole.Badge.drawingStyle
    val labelColor = KatariTheme.chart.neutral
    val trackColor = if (showsTracks) KatariTheme.chart.track else KatariTheme.chart.emptyMark
    val mutedColor = KatariTheme.chart.seriesMuted(color)
    val maxValue = values.maxOrNull()?.takeIf { it > 0L } ?: 1L
    Canvas(
        modifier
            .fillMaxWidth()
            .height(barAreaHeight + StatisticsMetrics.rhythmLabelArea)
            .semantics { contentDescription = description },
    ) {
        val slot = size.width / values.size
        val barWidth = minOf(slot * BAR_WIDTH_FRACTION, StatisticsMetrics.barMaxWidth.toPx())
        val barBottom = barAreaHeight.toPx()
        val radius = CornerRadius(StatisticsMetrics.rhythmBarCorner.toPx())
        val minHeight = StatisticsMetrics.rhythmBarMinHeight.toPx()
        val trackHeight = if (showsTracks) barBottom else minHeight
        drawFromStart {
            values.forEachIndexed { index, value ->
                val left = slot * index + (slot - barWidth) / 2f
                if (showsTracks || value <= 0L) {
                    drawRoundRect(
                        trackColor,
                        Offset(left, barBottom - trackHeight),
                        Size(barWidth, trackHeight),
                        radius,
                    )
                }
                if (value > 0L) {
                    val height = (barBottom * value / maxValue).coerceAtLeast(minHeight)
                    drawRoundRect(
                        color = if (index == highlightIndex) color else mutedColor,
                        topLeft = Offset(left, barBottom - height),
                        size = Size(barWidth, height),
                        cornerRadius = radius,
                    )
                }
            }
        }
        drawSlotLabels(labels, slot, barBottom, textMeasurer, labelStyle, labelColor)
    }
}

/**
 * Draws each label centred under its slot below [top], kept inside the canvas at both ends. Labels that would run into
 * each other are thinned out, so a caller can name every slot.
 */
internal fun DrawScope.drawSlotLabels(
    labels: List<String?>,
    slot: Float,
    top: Float,
    textMeasurer: TextMeasurer,
    style: TextStyle,
    color: Color,
) {
    val named = labels.withIndex().mapNotNull { (index, label) ->
        label?.let { index to textMeasurer.measure(it, style) }
    }
    val lefts = named.map { (index, layout) ->
        (slot * index + slot / 2f - layout.size.width / 2f)
            .coerceIn(0f, (size.width - layout.size.width).coerceAtLeast(0f))
    }
    val widths = named.map { (_, layout) -> layout.size.width.toFloat() }
    val centers = lefts.zip(widths) { left, width -> left + width / 2f }
    slotLabelsThatFit(centers, widths, LABEL_GAP.toPx()).forEach { shown ->
        drawText(
            textLayoutResult = named[shown].second,
            color = color,
            topLeft = fromStart(lefts[shown], top + LABEL_GAP.toPx(), widths[shown]),
        )
    }
}

/** Width of a bar in its slot, so neighbouring bars keep a gap. */
internal const val BAR_WIDTH_FRACTION = 0.7f
private val LABEL_GAP = KatariTheme.spacing.xs
