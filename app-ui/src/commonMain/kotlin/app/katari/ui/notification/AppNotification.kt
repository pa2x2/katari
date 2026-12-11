package app.katari.ui.notification

import app.katari.notification.NotificationKind
import coil3.Image
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import kotlin.time.Duration

/**
 * A notification the app posts, the same on every platform: [NotificationPoster] posts it the platform's way. One with
 * [progress] tells of work under way and stays until the work ends; the others tell a result.
 *
 * @param body the lines under the title, as plain text; null for none.
 * @param subtitle whose it is where that isn't always the same, such as the profile a library update ran for; null for
 * none.
 * @param publicBody what shows in place of [body] where the platform keeps notifications' content private, such as on
 * a locked screen; null for the platform's own wording.
 * @param image a picture of what it's about, such as an entry's cover, beside the text where the platform shows one.
 * @param onClick what answering the notification itself does; null for nothing.
 * @param timeout how long it shows before it's taken away; null for the platform's own default.
 */
data class AppNotification(
    val kind: NotificationKind,
    val title: String,
    val body: String? = null,
    val subtitle: String? = null,
    val publicBody: String? = null,
    val image: Image? = null,
    val progress: NotificationProgress? = null,
    val urgency: NotificationUrgency = NotificationUrgency.Normal,
    val onClick: NotificationResponse? = null,
    val actions: List<NotificationAction> = emptyList(),
    val timeout: Duration? = null,
) {
    val isOngoing: Boolean
        get() = progress != null
}

/** How far the work got: [done] of [total], or of an unknown amount while [total] is 0. */
data class NotificationProgress(val done: Int, val total: Int)

enum class NotificationUrgency {
    /** Shown quietly, as progress is: listed, without popping up if avoidable. */
    Low,
    Normal,
}

class NotificationAction(val label: String, val response: NotificationResponse)

sealed interface NotificationResponse {
    /** Brings the app forward and opens [destination] in it. */
    data class Open(val destination: HomeDestination) : NotificationResponse

    /** Opens [url] in the browser, or the app that takes such links, rather than in this app. */
    data class OpenLink(val url: String) : NotificationResponse

    /** Opens the file at [path] in the app the user has for files of [mimeType], rather than in this app. */
    data class OpenFile(val path: String, val mimeType: String) : NotificationResponse

    /**
     * Hands the document at [uri] to another app the user picks, through the platform's share sheet. A platform without
     * one leaves out what would answer this.
     */
    data class Share(val uri: String, val mimeType: String) : NotificationResponse

    /** Brings the app forward and runs [action] in it, such as asking a question over what it shows. */
    class Show(val action: () -> Unit) : NotificationResponse

    /** Runs [action] and leaves the app as it is, such as for stopping the work a notification shows. */
    class Run(val action: suspend () -> Unit) : NotificationResponse

    /**
     * Carries out [command] and leaves the app as it is. Unlike [Run], it still answers after the app's process has
     * ended, as a notification of what an update found stays long after the update.
     */
    data class Apply(val command: NotificationCommand) : NotificationResponse
}
