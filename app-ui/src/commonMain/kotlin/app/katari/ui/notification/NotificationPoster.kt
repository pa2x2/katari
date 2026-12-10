package app.katari.ui.notification

import app.katari.core.common.platform.PlatformFacility

/**
 * Posts the app's notifications through the platform's notification service. Posting under a key replaces what shows
 * under it, including what an earlier run of the app posted.
 */
@PlatformFacility
interface NotificationPoster {
    fun post(key: NotificationKey, notification: AppNotification)

    fun withdraw(key: NotificationKey)
}

/**
 * Where a notification shows: one at a time under each [name], or under each [tag] of it, such as one per profile.
 * Names never change once released, as a later run replaces what an earlier one posted by them.
 */
data class NotificationKey(val name: String, val tag: String? = null)
