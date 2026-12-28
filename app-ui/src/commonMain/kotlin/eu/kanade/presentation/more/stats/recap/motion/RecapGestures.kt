package eu.kanade.presentation.more.stats.recap.motion

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import eu.kanade.presentation.more.stats.recap.StoryMetrics
import kotlin.math.roundToInt

/** Drops book [index] of a pile of [count] onto the ones below it; the bottom book is the first to fall. */
@Composable
internal fun Modifier.recapFall(index: Int, count: Int): Modifier {
    val fall = rememberRecapEntrance(FALL_MILLIS, recapFallDelay(index, count), LinearEasing)
    val drop = recapFallingBook(index)
    return graphicsLayer { place(drop, fall.value) }
}

/** Drops a cover onto the page, where it settles. */
@Composable
internal fun Modifier.recapSet(): Modifier {
    val fall = rememberRecapEntrance(SET_MILLIS, easing = LinearEasing)
    return graphicsLayer { place(LoneCover, fall.value) }
}

/** Slaps a cover down in front of what is behind it, from close to the eye. */
@Composable
internal fun Modifier.recapLand(): Modifier {
    val land = rememberRecapEntrance(LAND_MILLIS, easing = LandEasing)
    return graphicsLayer {
        val left = 1f - land.value
        alpha = (land.value / LAND_SEEN).coerceIn(0f, 1f)
        scaleX = 1f + (LAND_SCALE - 1f) * left
        scaleY = scaleX
        rotationZ = LAND_DEGREES * left
    }
}

/** When book [index] of a pile of [count] starts to fall: a taller pile lands faster, so it never takes long. */
internal fun recapFallDelay(index: Int, count: Int): Int = (index * fallGap(count)).roundToInt()

/** How long a pile of [count] takes to land, for a figure that counts its books. */
internal fun recapFallCountMillis(count: Int): Int =
    if (count > QUICK_FALL_FROM) recapFallDelay(count, count) + COUNT_AFTER_FALL_MILLIS else SHORT_COUNT_MILLIS

internal fun recapFallingBook(index: Int): RecapDrop {
    val side = if (index % 2 == 0) -1 else 1
    return RecapDrop(
        height = StoryMetrics.pileFall,
        degrees = 4.5f * side,
        landsAt = 0.62f,
        bounce = StoryMetrics.pileBounce,
        bounceDegrees = -0.8f * side,
        bouncesAt = 0.8f,
    )
}

/**
 * A fall from [height] with a turn of [degrees] that lands at [landsAt] of its length, bounces up by [bounce] at
 * [bouncesAt] and rests.
 */
internal class RecapDrop(
    private val height: Dp,
    private val degrees: Float,
    private val landsAt: Float,
    private val bounce: Dp,
    private val bounceDegrees: Float,
    private val bouncesAt: Float,
) {
    /** How far above its place the book is at [progress], and how far it's turned. */
    fun at(progress: Float): Pair<Dp, Float> {
        if (progress < landsAt) {
            val left = 1f - FallEasing.transform(progress / landsAt)
            return height * left to degrees * left
        }
        val risen = if (progress < bouncesAt) {
            EaseOut.transform((progress - landsAt) / (bouncesAt - landsAt))
        } else {
            1f - EaseIn.transform((progress - bouncesAt) / (1f - bouncesAt))
        }
        return bounce * risen to bounceDegrees * risen
    }
}

private fun GraphicsLayerScope.place(drop: RecapDrop, progress: Float) {
    val (height, degrees) = drop.at(progress)
    alpha = (progress / FALL_SEEN).coerceIn(0f, 1f)
    translationY = -height.toPx()
    rotationZ = degrees
}

private fun fallGap(count: Int): Float = when {
    count > TALL_PILE_FROM -> TALL_PILE_MILLIS / count
    count > QUICK_FALL_FROM -> 85f
    else -> 240f
}

private val LoneCover = RecapDrop(
    height = StoryMetrics.coverFall,
    degrees = -5f,
    landsAt = 0.55f,
    bounce = StoryMetrics.coverBounce,
    bounceDegrees = 1f,
    bouncesAt = 0.76f,
)

internal const val FALL_MILLIS = 620
private const val SET_MILLIS = 760
private const val LAND_MILLIS = 620
private const val LAND_SCALE = 1.9f
private const val LAND_DEGREES = -7f
private const val QUICK_FALL_FROM = 6
private const val TALL_PILE_FROM = 18
private const val TALL_PILE_MILLIS = 1_500f
private const val SHORT_COUNT_MILLIS = 700
private const val COUNT_AFTER_FALL_MILLIS = 200

/** How far into a gesture its book can be fully seen; before that it fades in, so none hangs above the page. */
internal const val FALL_SEEN = 0.12f
private const val LAND_SEEN = 0.35f

private val FallEasing = CubicBezierEasing(0.5f, 0f, 0.9f, 0.6f)
private val LandEasing = CubicBezierEasing(0.2f, 1.5f, 0.4f, 1f)
