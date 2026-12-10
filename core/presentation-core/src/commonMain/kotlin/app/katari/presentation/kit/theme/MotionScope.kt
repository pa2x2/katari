package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.plus

/**
 * A coroutine scope bound to the composition, as [rememberCoroutineScope] gives, in which animations end at once while
 * motion is reduced ([KatariTheme.reducedMotion]): a page turn, pan or zoom launched in it jumps to where it ends.
 */
@Composable
fun rememberMotionScope(): CoroutineScope {
    val scope = rememberCoroutineScope()
    val reduced = KatariTheme.reducedMotion
    return remember(scope, reduced) { if (reduced) scope + NoMotion else scope }
}

// Compose's animations scale their durations by this, and end at once at 0, as Android's Remove animations makes them
private object NoMotion : MotionDurationScale {
    override val scaleFactor: Float = 0f
}
