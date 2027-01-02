package app.katari.desktop.notification

import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationResponse

/**
 * The operating system's notification service, which shows the app's notifications outside its window. Each
 * notification is shown under a key the app picks, and showing another under the same key replaces it where it is, as
 * Android replaces a notification by its id, including one an earlier run of the app showed. Calls return at once and
 * are carried out in order on the service's own thread, which also tells [Listener] what became of them.
 */
interface SystemNotifications {
    fun show(key: String, notification: AppNotification)

    /** Takes the notification under [key] away, if one shows, even one an earlier run of the app showed. */
    fun withdraw(key: String)

    /**
     * Takes in what an earlier run of the app left: takes away what shows work under way, which ended with that run, as
     * when it crashed, and answers the rest when the user does. Called as the app starts.
     */
    fun resume()

    /**
     * Takes away the notifications of work under way, whose work ends with the app, and stops: called as the app
     * ends. Waits a moment for the service to take them.
     */
    fun close()

    interface Listener {
        /**
         * The user answered a notification with [response]. [activationToken] is what the desktop sent to let the app's
         * window take the focus for it, or null when it sent none.
         */
        fun answered(response: NotificationResponse, activationToken: String?)

        /** There was no notification service to show [notification] with. */
        fun unshown(notification: AppNotification)
    }
}
