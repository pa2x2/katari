package app.katari.desktop.player

import app.katari.core.metro.AppCoroutineScope
import app.katari.profiles.lock.ActiveProfileLock
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Closes the player when the open profile locks, so the window, its preview and the desktop's media controls stop
 * showing what was open; the home's profile gate covers the rest. Apart from the window's content, which doesn't
 * recompose while the window is hidden.
 */
@Inject
class PlayerLock(
    private val lock: ActiveProfileLock,
    private val player: WindowAnimePlayer,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch(Dispatchers.Main) {
            lock.isHeld.collect { held -> if (held) player.visit?.let(player::close) }
        }
    }
}
