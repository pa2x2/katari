package eu.kanade.tachiyomi.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.rememberLifecycleOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.rememberNavigationEventDispatcherOwner
import app.katari.presentation.kit.pager.ScreenPresence

/**
 * Gives [content], a home tab, no more life than its [presence] calls for, as it can be built without being open. Only
 * the open tab is resumed, so what happens as a tab is opened belongs in a resume effect; one a swipe can go to is
 * started, which keeps it up to date; the rest are paused. Only the open tab answers Back and says that the app has
 * something to show.
 */
@Composable
internal fun HomeTabPresence(presence: ScreenPresence, content: @Composable () -> Unit) {
    val open by rememberUpdatedState(presence == ScreenPresence.Open)
    val readiness = LocalHomeContentReadiness.current
    val tabReadiness = remember(readiness) { HomeContentReadiness { if (open) readiness.onContentReady() } }
    val lifecycleOwner = rememberLifecycleOwner(
        maxLifecycle = when (presence) {
            ScreenPresence.Open -> Lifecycle.State.RESUMED
            ScreenPresence.Beside -> Lifecycle.State.STARTED
            ScreenPresence.Away -> Lifecycle.State.CREATED
        },
    )
    CompositionLocalProvider(
        LocalLifecycleOwner provides lifecycleOwner,
        LocalNavigationEventDispatcherOwner provides rememberNavigationEventDispatcherOwner(enabled = open),
        LocalHomeContentReadiness provides tabReadiness,
        content = content,
    )
}
