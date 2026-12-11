package app.katari.ui.notification

import app.katari.core.common.platform.PlatformFacility

/**
 * Posts the app's notifications through the platform's notification service. Posting under a key replaces what shows
 * under it, including what an earlier run of the app posted.
 */
@PlatformFacility
interface NotificationPoster {
    /** Whether the platform shows a notification's [AppNotification.image]; where it doesn't, none need be loaded. */
    val showsImages: Boolean

    fun post(key: NotificationKey, notification: AppNotification)

    /**
     * Posts [summary] under [key] with [members], each under its own key, as one group: such as what a library update
     * found, with a notification for each entry. Where the platform doesn't group notifications, a group of one shows
     * only its member, and a larger one only its summary, so that one update doesn't fill the screen.
     */
    fun postGroup(key: NotificationKey, summary: AppNotification, members: Map<NotificationKey, AppNotification>)

    fun withdraw(key: NotificationKey)
}

/**
 * Where a notification shows: one at a time under each [name], or under each [tag] of it, such as one per profile.
 * Names never change once released, as a later run replaces what an earlier one posted by them.
 */
data class NotificationKey(val name: String, val tag: String? = null)
