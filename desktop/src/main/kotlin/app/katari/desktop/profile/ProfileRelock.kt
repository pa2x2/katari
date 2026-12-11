package app.katari.desktop.profile

import app.katari.core.metro.AppCoroutineScope
import app.katari.desktop.player.WindowAnimePlayer
import app.katari.desktop.presence.AppPresence
import app.katari.profiles.lock.ActiveProfileLock
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Locks the open profile again once the user has been away from the app ([AppPresence]) for its "Lock when idle" time
 * ([ActiveProfileLock.holdAfterAbsence]), and closes the player when it locks, so the window, its preview and the
 * desktop's media controls stop showing what was open; the window's profile gate covers the rest.
 */
@SingleIn(AppScope::class)
@Inject
class ProfileRelock(
    private val presence: AppPresence,
    private val lock: ActiveProfileLock,
    private val player: WindowAnimePlayer,
    @AppCoroutineScope private val scope: CoroutineScope,
) {
    fun start() {
        scope.launch { lock.holdAfterAbsence(presence.isAway) }
        scope.launch(Dispatchers.Main) {
            lock.isHeld.collect { held -> if (held) player.visit?.let(player::close) }
        }
    }
}
