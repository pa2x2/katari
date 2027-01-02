package app.katari.ui.viewer.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.player.AnimePlayer
import app.katari.entry.interactions.player.AnimePlayerDestination
import app.katari.entry.interactions.player.AnimePlayerRequest
import app.katari.profiles.lock.ActiveProfileLock
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.ui.webview.WebViewDestination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * The player in the app's own window, for a platform that gives it none: one [visit] at a time, opened as a screen of
 * the window's navigation ([navigatorOf]) that the player fills ([AnimePlayerScreen]), while the player itself is
 * composed by [Layer] over the window's screens. So it can leave the navigation for its picture-in-picture window, the
 * main window going back to the screen under it, and come back over whatever the main window shows by then, the same
 * player and stream playing on throughout.
 *
 * Opening an episode while a visit is on, as from a notification, ends that visit, picture-in-picture or not, and the
 * new one takes its place along with anything opened over it. The open profile locking ends it too, so neither its
 * windows nor the system's media controls go on showing what was open.
 */
class AnimePlayerScreens(
    internal val player: AnimePlayer,
    internal val webView: WebViewDestination,
    private val lock: ActiveProfileLock,
    private val scope: CoroutineScope,
    private val windowHidden: StateFlow<Boolean>,
    private val bringWindowForward: () -> Unit,
    private val navigatorOf: (PlatformContext) -> Navigator,
) : AnimePlayerDestination {
    internal var visit by mutableStateOf<AnimePlayerVisit?>(null)
        private set
    private var lockWatch: Job? = null

    /** Whether a player plays in its picture-in-picture window. Backed by snapshot state. */
    val inPictureInPicture: Boolean get() = visit?.inPictureInPicture == true

    override fun open(context: PlatformContext, request: AnimePlayerRequest) {
        val navigator = navigatorOf(context)
        val visit = AnimePlayerVisit(request, navigator, windowHidden, bringWindowForward)
        val screen = checkNotNull(visit.screen)
        this.visit = visit
        closeOnceLocked(visit)
        if (navigator.items.any { it is AnimePlayerScreen }) {
            val _ = navigator.popUntil { it is AnimePlayerScreen }
            navigator.replace(screen)
        } else {
            navigator.push(screen)
        }
    }

    internal fun close(visit: AnimePlayerVisit) {
        if (this.visit !== visit) return
        this.visit = null
        lockWatch?.cancel()
        visit.end()
    }

    // Apart from the window's content, which doesn't recompose while the window is hidden
    private fun closeOnceLocked(visit: AnimePlayerVisit) {
        lockWatch?.cancel()
        lockWatch = scope.launch(Dispatchers.Main) {
            val _ = lock.isHeld.dropWhile { it }.first { it }
            close(visit)
        }
    }
}
