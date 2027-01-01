package app.katari.desktop.sync

import app.katari.sync.client.trigger.SyncBackgroundAccess
import dev.zacsweers.metro.Inject

@Inject
class DesktopSyncBackgroundAccess : SyncBackgroundAccess {
    // The app runs on in the tray, its live channel open, until the person quits it
    override fun keepConnected(connected: Boolean) = Unit

    // A desktop has no battery saver that asks apps to hold back
    override fun allowsBackgroundSync(): Boolean = true
}
