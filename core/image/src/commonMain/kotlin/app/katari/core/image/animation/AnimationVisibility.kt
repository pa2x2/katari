package app.katari.core.image.animation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.flow.first

/**
 * Whether the animations drawn in the node marked with [animationVisibility] play: while any of that node is inside the
 * window and the screen is started. Composed neighbours a pager or list keeps off screen, and screens in the
 * background, hold their frame instead of decoding more.
 */
@Stable
class AnimationVisibility internal constructor() {
    internal var onScreen by mutableStateOf(false)
    internal var started by mutableStateOf(false)

    val isPlaying: Boolean get() = onScreen && started

    suspend fun awaitPlaying() {
        if (!isPlaying) snapshotFlow { isPlaying }.first { it }
    }
}

@Composable
fun rememberAnimationVisibility(): AnimationVisibility {
    val visibility = remember { AnimationVisibility() }
    LifecycleStartEffect(visibility) {
        visibility.started = true
        onStopOrDispose { visibility.started = false }
    }
    return visibility
}

fun Modifier.animationVisibility(visibility: AnimationVisibility): Modifier =
    onVisibilityChanged(minFractionVisible = 0f) { visibility.onScreen = it }
