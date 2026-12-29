package eu.kanade.presentation.more.stats.recap.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.content.StoryLetterRole
import app.katari.presentation.kit.content.StoryLetters
import kotlin.math.roundToLong

/*
 * A page enters with one gesture: its words are there at once, and only what carries its fact moves.
 */

/**
 * How far a part of the page's gesture has played, eased from 0 to 1, starting [delayMillis] into the entrance. The
 * value settles at 1, so what reads it stops being redrawn.
 */
@Composable
internal fun rememberRecapEntrance(
    durationMillis: Int,
    delayMillis: Int = 0,
    easing: Easing = RecapSettle,
): State<Float> {
    val clock = LocalRecapClock.current
    return remember(clock, durationMillis, delayMillis, easing) {
        clock.expectEntranceUntil((delayMillis + durationMillis).toLong())
        derivedStateOf {
            if (clock.entranceSkipped) return@derivedStateOf 1f
            val played = (clock.entranceMillis - delayMillis).toFloat() / durationMillis
            easing.transform(played.coerceIn(0f, 1f))
        }
    }
}

/** How far the page's count-up has gone, 0 to 1, for anything that should move in step with the number. */
@Composable
internal fun rememberRecapCount(durationMillis: Int = COUNT_MILLIS, delayMillis: Int = 0): State<Float> =
    rememberRecapEntrance(durationMillis, delayMillis, EaseOutCubic)

/** A figure that counts up from zero, slowing as it lands on [value]. */
@Composable
internal fun RecapCountUp(
    value: Long,
    format: (Long) -> String,
    role: StoryLetterRole,
    modifier: Modifier = Modifier,
    count: State<Float> = rememberRecapCount(),
) {
    val progress by count
    StoryLetters(
        text = format((value * progress).roundToLong()),
        role = role,
        longest = format(value),
        modifier = modifier,
    )
}

/** Decelerates to rest. */
internal val RecapSettle = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)

/** Overshoots a little before it rests, for what grows. */
internal val RecapGrow = CubicBezierEasing(0.2f, 1.2f, 0.35f, 1f)

private const val COUNT_MILLIS = 1_500
