package eu.kanade.presentation.more.stats.recap.components.time

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.content.drawnFromStart
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.components.recapBand
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance
import eu.kanade.tachiyomi.ui.stats.recap.story.RecapSitting
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.math.ceil

/**
 * A day from midnight to midnight along the page, from edge to edge, with each of its [sittings] where it was. A day
 * that went on past midnight gets a longer line, with midnight marked.
 */
@Composable
internal fun RecapDayTrack(
    date: LocalDate,
    sittings: List<RecapSitting>,
    hourLabel: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalRecapPalette.current
    val wipe by rememberRecapEntrance(WIPE_MILLIS, easing = WipeEasing)
    val hours = maxOf(HOURS_IN_DAY, ceil(date.hoursTo(sittings.maxOf { it.to })).toInt())
    Column(modifier) {
        Spacer(
            Modifier
                .recapBand(palette.inkFaint)
                .fillMaxWidth()
                .height(StoryMetrics.dayTrackHeight)
                .drawnFromStart()
                .drawBehind {
                    clipRect(right = size.width * wipe) {
                        sittings.forEach { sitting ->
                            val from = date.hoursTo(sitting.from) / hours * size.width
                            val to = date.hoursTo(sitting.to) / hours * size.width
                            val width = maxOf(to - from, StoryMetrics.sittingMin.toPx())
                            drawRect(palette.ink, Offset(from, 0f), Size(width, size.height))
                        }
                    }
                    if (hours > HOURS_IN_DAY) {
                        val x = size.width * HOURS_IN_DAY / hours
                        val dash = StoryMetrics.midnightDash.toPx()
                        drawLine(
                            color = palette.inkMuted,
                            start = Offset(x, 0f),
                            end = Offset(x, size.height),
                            strokeWidth = StoryMetrics.timeCellGap.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
                        )
                    }
                },
        )
        val marked = listOfNotNull(6, 12, 18, HOURS_IN_DAY.takeIf { hours > HOURS_IN_DAY })
        Layout(
            content = {
                marked.forEach {
                    Text(
                        hourLabel(it % HOURS_IN_DAY),
                        role = TextRole.Caption,
                        tone = ContentTone.Secondary,
                        maxLines = 1,
                    )
                }
            },
            modifier = Modifier.recapBand(Color.Transparent).padding(top = KatariTheme.spacing.xs),
        ) { measurables, constraints ->
            val labels = measurables.map { it.measure(Constraints()) }
            layout(constraints.maxWidth, labels.maxOf { it.height }) {
                labels.forEachIndexed { index, label ->
                    val x = constraints.maxWidth * marked[index] / hours - label.width / 2
                    label.placeRelative(x.coerceIn(0, constraints.maxWidth - label.width), 0)
                }
            }
        }
    }
}

private fun LocalDate.hoursTo(moment: LocalDateTime): Float =
    (Duration.between(atStartOfDay(), moment).toMinutes() / 60f).coerceAtLeast(0f)

private const val HOURS_IN_DAY = 24
private const val WIPE_MILLIS = 1_500
private val WipeEasing = CubicBezierEasing(0.3f, 0f, 0.2f, 1f)
