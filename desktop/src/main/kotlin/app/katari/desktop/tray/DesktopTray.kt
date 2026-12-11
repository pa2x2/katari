package app.katari.desktop.tray

import kotlinx.coroutines.flow.StateFlow

/**
 * The tray the operating system's desktop runs, where the app's icon brings its window back and quits the app. Each
 * operating system has its own, chosen in `TrayBindings`: [StatusNotifierItem] on Linux.
 */
internal fun interface DesktopTray {
    /**
     * An icon named [title], whose menu opens the window with [openLabel] and quits the app with [quitLabel]. Clicking
     * the icon or an item of its menu hands [onRequest] what was asked, on a thread of the tray's own.
     */
    fun icon(
        id: String,
        title: String,
        openLabel: String,
        quitLabel: String,
        onRequest: (TrayRequest) -> Unit,
    ): TrayIcon
}

/** The app's icon in the [DesktopTray], served from [start] until [close], and in the tray while [show]n. */
internal interface TrayIcon : AutoCloseable {
    /** Whether the desktop runs a tray the icon can show in. */
    val hostAvailable: StateFlow<Boolean>

    val isShown: StateFlow<Boolean>

    fun start()

    fun show(show: Boolean)
}

/** What the tray asks the app for: through its icon, to open the window, and through its menu, either. */
internal enum class TrayCommand {
    Open,
    Quit,
}

/**
 * [command] with the token the tray got from the desktop for the click that asked, which lets the window that answers
 * take the focus; null where the tray got none.
 */
internal data class TrayRequest(val command: TrayCommand, val activationToken: String?)
