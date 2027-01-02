package app.katari.sync.client.trigger

import app.katari.core.common.platform.OptionalPlatformFacility

/**
 * What sync may do once the person leaves the app, on a system that stops such an app or holds its work back. Elsewhere,
 * as on a desktop, where the app runs on in the tray with its live channel open, nothing has to be asked for.
 */
@OptionalPlatformFacility
interface SyncBackgroundAccess {
    /**
     * Keeps the app running while [connected], so the live channel stays open with the app closed, or lets it stop.
     * The platform tells [SyncTriggers.connectedInBackground] while it does.
     */
    fun keepConnected(connected: Boolean)

    /** False while battery saver or a background restriction is on, which pauses background sync (D022). */
    fun allowsBackgroundSync(): Boolean
}
