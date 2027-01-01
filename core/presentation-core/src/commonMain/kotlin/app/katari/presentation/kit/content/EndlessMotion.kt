package app.katari.presentation.kit.content

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember

/**
 * Whether the content is where it can be seen; false in a screen kept built beside the open one, as a
 * [app.katari.presentation.kit.pager.ScreenPager] does. What moves without end holds still there, since each of its
 * frames would redraw the window for nothing.
 */
internal val LocalContentInView = compositionLocalOf { true }

/** Goes evenly from 0 to [target] in [millis] over and over, for what turns or pulses while it shows. */
@Composable
internal fun endlessProgress(target: Float, millis: Int, label: String): State<Float> {
    if (!LocalContentInView.current) return remember { mutableFloatStateOf(0f) }
    return rememberInfiniteTransition(label).animateFloat(
        initialValue = 0f,
        targetValue = target,
        animationSpec = infiniteRepeatable(tween(millis, easing = LinearEasing)),
        label = label,
    )
}
