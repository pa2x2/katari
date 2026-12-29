package app.katari.desktop.presence

import app.katari.desktop.window.MainWindowVisibility
import app.katari.ui.host.AppPresence
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * The person has left the app, as when Android's goes to the background, while the main window is minimized or hidden
 * in the tray and no picture-in-picture window is open, or while the screen is locked. A window that is only covered
 * by others still counts as in view, since a desktop doesn't tell.
 */
@SingleIn(AppScope::class)
@Inject
class DesktopAppPresence(screenLock: ScreenLock, mainWindow: MainWindowVisibility) : AppPresence {
    private val mainWindowMinimized = MutableStateFlow(false)
    private val pictureInPictureOpen = MutableStateFlow(false)

    override val isAway: Flow<Boolean> = combine(
        mainWindowMinimized,
        mainWindow.isHidden,
        pictureInPictureOpen,
        screenLock.isLocked,
    ) { minimized, hidden, pictureInPicture, locked ->
        locked || ((minimized || hidden) && !pictureInPicture)
    }.distinctUntilChanged()

    fun mainWindowMinimized(minimized: Boolean) {
        mainWindowMinimized.value = minimized
    }

    fun pictureInPictureOpen(open: Boolean) {
        pictureInPictureOpen.value = open
    }
}
