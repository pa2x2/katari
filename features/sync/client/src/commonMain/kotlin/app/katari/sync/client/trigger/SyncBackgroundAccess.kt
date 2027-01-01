package app.katari.sync.client.trigger

import app.katari.core.common.platform.PlatformFacility

/** What the platform lets sync do while the app isn't in front. */
@PlatformFacility
interface SyncBackgroundAccess {
    /**
     * Keeps the app running while [connected], so the live channel stays open with the app closed, or lets it stop.
     * The platform tells [SyncTriggers.connectedInBackground] while it does. Only where an app closed by the person
     * stops running: a desktop app keeps running in the tray.
     */
    fun keepConnected(connected: Boolean)

    /** False while battery saver or a background restriction is on, which pauses background sync (D022). */
    fun allowsBackgroundSync(): Boolean
}
