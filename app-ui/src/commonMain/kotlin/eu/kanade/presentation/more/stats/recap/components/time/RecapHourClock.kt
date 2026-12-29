package eu.kanade.presentation.more.stats.recap.components.time

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.content.StoryLetters
import app.katari.presentation.kit.content.drawingStyle
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import eu.kanade.presentation.more.stats.recap.components.LocalRecapPalette
import eu.kanade.presentation.more.stats.recap.motion.RecapGrow
import eu.kanade.presentation.more.stats.recap.motion.rememberRecapEntrance
import kotlin.math.cos
import kotlin.math.sin

/**
 * A day as a clock face: one wedge per hour, growing outward with the time spent in it; hours without any stay empty.
 * Noon is at the top, as on the 12-hour faces most people read, so the waking day fills the upper half. A hand runs once
 * round the face and stops at [topHour], and each hour grows as the hand passes it.
 *
 * @param hourlyDurationMillis 24 values from midnight.
 */
@Composable
internal fun RecapHourClock(
    hourlyDurationMillis: List<Long>,
    topHour: Int,
    hourLabel: (Int) -> String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalRecapPalette.current
    val played = rememberRecapEntrance(ROUND_MILLIS + GROW_MILLIS, easing = LinearEasing)
    val passes = remember(topHour) { List(HOURS_IN_DAY) { passMillis(it, topHour) } }
    val measurer = rememberTextMeasurer()
    val labelStyle = TextRole.Caption.drawingStyle
    val max = hourlyDurationMillis.max().coerceAtLeast(1L).toFloat()
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val face = size.minDimension / 2f
            val outer = face * OUTER_SHARE
            val inner = face * INNER_SHARE
            val millis = played.value * (ROUND_MILLIS + GROW_MILLIS)
            drawCircle(palette.shade, radius = face)
            hourlyDurationMillis.forEachIndexed { hour, duration ->
                if (duration <= 0L) return@forEachIndexed
                val share = duration / max
                val grown = RecapGrow.transform(((millis - passes[hour]) / GROW_MILLIS).coerceIn(0f, 1f))
                if (grown == 0f) return@forEachIndexed
                val radius = inner + (outer - inner) * maxOf(MIN_SHARE, share) * grown
                drawPath(wedge(hour, inner, radius), if (share >= BUSY_SHARE) palette.ink else palette.inkMuted)
            }
            val round = RoundEasing.transform((millis / ROUND_MILLIS).coerceIn(0f, 1f))
            rotate(startOf(topHour) + WEDGE_DEGREES / 2f + FULL_CIRCLE * (round - 1f)) {
                drawLine(
                    color = palette.ink,
                    start = center + Offset(inner, 0f),
                    end = center + Offset(outer * HAND_SHARE, 0f),
                    strokeWidth = StoryMetrics.hourHand.toPx(),
                    cap = StrokeCap.Round,
                )
            }
            listOf(0, 6, 12, 18).forEach { hour ->
                val angle = Math.toRadians(startOf(hour).toDouble())
                val label = measurer.measure(hourLabel(hour), labelStyle)
                val distance = (face + outer * HAND_SHARE) / 2f
                val middle = center + Offset((distance * cos(angle)).toFloat(), (distance * sin(angle)).toFloat())
                // The labels beside the face's middle are wider than its rim, so they lean in as far as they need.
                val reach = face - StoryMetrics.hourHand.toPx() * 2 - label.size.width / 2f
                drawText(
                    label,
                    color = palette.muted,
                    topLeft = Offset(
                        middle.x.coerceIn(center.x - reach, center.x + reach) - label.size.width / 2f,
                        middle.y - label.size.height / 2f,
                    ),
                )
            }
        }
        StoryLetters(hourLabel(topHour), StoryLetterRole.Heading)
    }
}

private fun DrawScope.wedge(hour: Int, inner: Float, outer: Float): Path {
    val start = startOf(hour) + GAP_DEGREES / 2f
    val sweep = WEDGE_DEGREES - GAP_DEGREES
    return Path().apply {
        arcTo(circleBounds(center, outer), start, sweep, forceMoveTo = true)
        arcTo(circleBounds(center, inner), start + sweep, -sweep, forceMoveTo = false)
        close()
    }
}

/** Where [hour] starts on the dial, in degrees clockwise from 3 o'clock as Canvas measures them. */
private fun startOf(hour: Int): Float = (hour - NOON) * WEDGE_DEGREES - 90f

private fun circleBounds(center: Offset, radius: Float) =
    Rect(center - Offset(radius, radius), Size(radius * 2, radius * 2))

/** When the hand, on its round from [topHour] back to it, passes [hour]. */
private fun passMillis(hour: Int, topHour: Int): Float {
    val passed = (hour - topHour + HOURS_IN_DAY) % HOURS_IN_DAY
    if (passed == 0) return ROUND_MILLIS.toFloat()
    var before = 0f
    var after = 1f
    repeat(PASS_STEPS) {
        val middle = (before + after) / 2f
        if (RoundEasing.transform(middle) * HOURS_IN_DAY < passed) before = middle else after = middle
    }
    return after * ROUND_MILLIS
}

private const val HOURS_IN_DAY = 24
private const val NOON = 12
private const val FULL_CIRCLE = 360f
private const val WEDGE_DEGREES = 15f
private const val GAP_DEGREES = 1.8f

/** Radii against the face's: the hours start around the label in the middle and leave a rim for the labels. */
private const val INNER_SHARE = 0.26f
private const val OUTER_SHARE = 0.78f
private const val HAND_SHARE = 1.03f

/** The least a wedge shows, so a little time still reads as some; no time shows no wedge. */
private const val MIN_SHARE = 0.05f
private const val BUSY_SHARE = 0.77f
private const val ROUND_MILLIS = 1_700
private const val GROW_MILLIS = 380
private const val PASS_STEPS = 16
private val RoundEasing = CubicBezierEasing(0.35f, 0f, 0.2f, 1f)
