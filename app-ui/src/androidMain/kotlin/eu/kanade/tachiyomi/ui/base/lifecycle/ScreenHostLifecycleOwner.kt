package eu.kanade.tachiyomi.ui.base.lifecycle

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import cafe.adriel.voyager.androidx.AndroidScreenLifecycleOwner
import cafe.adriel.voyager.core.lifecycle.NavigatorScreenLifecycleProvider
import cafe.adriel.voyager.core.lifecycle.ScreenLifecycleContentProvider
import cafe.adriel.voyager.core.lifecycle.ScreenLifecycleOwner
import cafe.adriel.voyager.core.lifecycle.ScreenLifecycleStore
import cafe.adriel.voyager.core.screen.Screen

/**
 * The lifecycle around a screen, the same one for as long as the screen is in its navigator, whichever activity shows
 * it: it follows the enclosing lifecycle of the moment.
 *
 * Screens outlive their activity when a new text size, dark mode or language rebuilds it, but Voyager's
 * [AndroidScreenLifecycleOwner] keeps following the first lifecycle it finds around it. Left with the activity's own, a
 * screen that was open would stay resumed for good: it never hears that the app was left and returned to, so it doesn't
 * read again what may have changed meanwhile, and what it stops in the background goes on.
 */
class ScreenHostLifecycleOwner private constructor() : ScreenLifecycleOwner, LifecycleOwner {
    override val lifecycle = LifecycleRegistry(this)

    @Composable
    override fun ProvideBeforeScreenContent(
        provideSaveableState: @Composable (suffixKey: String, content: @Composable () -> Unit) -> Unit,
        content: @Composable () -> Unit,
    ) {
        val enclosing = LocalLifecycleOwner.current
        DisposableEffect(enclosing) {
            val follow = LifecycleEventObserver { source, _ -> moveTo(source.lifecycle.currentState) }
            enclosing.lifecycle.addObserver(follow)
            onDispose {
                enclosing.lifecycle.removeObserver(follow)
                moveTo(Lifecycle.State.CREATED)
            }
        }
        CompositionLocalProvider(LocalLifecycleOwner provides this, content = content)
    }

    // An activity that ends doesn't end the screen, and a destroyed lifecycle couldn't follow the next activity
    private fun moveTo(state: Lifecycle.State) {
        lifecycle.currentState = state.coerceAtLeast(Lifecycle.State.CREATED)
    }

    /**
     * Gives each screen of a navigator this lifecycle and, inside it, Voyager's own owner; install it with Voyager's
     * `LocalNavigatorScreenLifecycleProvider`.
     */
    companion object : NavigatorScreenLifecycleProvider {
        override fun provide(screen: Screen): List<ScreenLifecycleContentProvider> = listOf(
            ScreenLifecycleStore.get(screen) { ScreenHostLifecycleOwner() },
            AndroidScreenLifecycleOwner.get(screen),
        )
    }
}
