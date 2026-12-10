package app.katari.presentation.kit.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.MotionDurationScale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.plus

/**
 * A coroutine scope bound to the composition, as [rememberCoroutineScope] gives, in which animations end at once while
 * motion is reduced ([KatariTheme.reducedMotion]): a page turn, pan or zoom launched in it jumps to where it ends. The
 * scope stays the same as motion is reduced or restored, so handlers that keep it, such as gesture handlers, follow the
 * change.
 */
@Composable
fun rememberMotionScope(): CoroutineScope {
    val scope = rememberCoroutineScope()
    val reduced = rememberUpdatedState(KatariTheme.reducedMotion)
    return remember(scope) { scope + MotionWhileUnreduced(reduced, scope.coroutineContext[MotionDurationScale]) }
}

// Compose's animations read this on every frame and end at once at 0, as Android's Remove animations makes them, so
// one under way when motion is reduced ends there. Otherwise the platform's own scale, such as Android's animator
// duration scale, applies.
private class MotionWhileUnreduced(
    private val reduced: State<Boolean>,
    private val platform: MotionDurationScale?,
) : MotionDurationScale {
    override val scaleFactor: Float
        get() = if (reduced.value) 0f else platform?.scaleFactor ?: 1f
}
