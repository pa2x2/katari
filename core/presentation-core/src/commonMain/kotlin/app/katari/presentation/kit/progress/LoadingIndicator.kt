package app.katari.presentation.kit.progress

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.LoadingIndicatorDefaults
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.LocalContentColor
import app.katari.presentation.kit.theme.color

/**
 * The app's only indeterminate wait indicator. As a tanuki does in stories, it turns Pon's leaf into something else: a
 * book, a play button and a comic panel, what Katari opens, tumbling from one to the next. It stays the leaf where
 * motion is reduced. Determinate progress keeps its ring or bar so the amount stays readable.
 */
@Composable
fun LoadingIndicator(
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Primary,
) {
    val color = tone.color(fallback = LocalContentColor.current)
    val still = KatariTheme.reducedMotion
    val turns = if (still) remember { mutableFloatStateOf(0f) } else runningTurns()
    val path = remember { Path() }
    Spacer(
        modifier
            .progressSemantics()
            .size(LoadingIndicatorDefaults.ContainerWidth, LoadingIndicatorDefaults.ContainerHeight)
            .drawBehind {
                val turn = turns.value.toInt() % LeafTurns.size
                val passed = turns.value % 1f
                val moved = ((passed - RESTING_PART) / (1f - RESTING_PART)).coerceAtLeast(0f)
                LeafTurns[turn].toPath(ShapeEasing.transform(moved), path)
                // Upright halfway through the rest, so the drift leans it as far one way as the other
                val angle = DRIFT_DEGREES * (passed - RESTING_PART / 2) +
                    (LEAF_TURN_DEGREES - DRIFT_DEGREES) * SpinEasing.transform(moved)
                val shapeSize = size.minDimension *
                    (LoadingIndicatorDefaults.IndicatorSize / LoadingIndicatorDefaults.ContainerWidth)
                withTransform({
                    translate(center.x, center.y)
                    rotate(if (still) 0f else angle, pivot = Offset.Zero)
                    scale(shapeSize / LEAF_SHAPE_SIZE, pivot = Offset.Zero)
                }) {
                    drawPath(path, color)
                }
            },
    )
}

/** How many shapes the indicator has turned into since it started, from the leaf and back to it. */
@Composable
private fun runningTurns(): State<Float> = rememberInfiniteTransition().animateFloat(
    initialValue = 0f,
    targetValue = LeafTurns.size.toFloat(),
    animationSpec = infiniteRepeatable(tween(LeafTurns.size * TURN_MILLIS, easing = LinearEasing)),
)

private const val TURN_MILLIS = 700

/** How much of a turn a shape keeps its form for, long enough to be recognised, before it becomes the next. */
private const val RESTING_PART = 0.25f

/** How far of each turn is a steady drift that never stops, so the wait doesn't look stuck while a shape rests. */
private const val DRIFT_DEGREES = 50f

private val ShapeEasing = CubicBezierEasing(0.3f, 1.4f, 0.5f, 1f)

/** Never overshoots: springing back would cancel the drift and stop the drawing for a moment. */
private val SpinEasing = CubicBezierEasing(0.35f, 0.3f, 0.4f, 1f)
