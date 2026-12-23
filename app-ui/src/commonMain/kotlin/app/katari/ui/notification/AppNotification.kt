package app.katari.ui.notification

import app.katari.notification.NotificationKind
import coil3.Image
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import kotlinx.serialization.Serializable
import kotlin.time.Duration

/**
 * A notification the app posts, the same on every platform: [NotificationPoster] posts it the platform's way. One that
 * [isOngoing] tells of work under way; the others tell a result.
 *
 * @param body the lines under the title, as plain text; null for none.
 * @param subtitle whose it is where that isn't always the same, such as the profile a library update ran for; null for
 * none.
 * @param publicBody what shows in place of [body] where the platform keeps notifications' content private, such as on
 * a locked screen; null for the platform's own wording.
 * @param image a picture of what it's about, such as an entry's cover, beside the text where the platform shows one.
 * @param onClick what answering the notification itself does; null for nothing.
 * @param isOngoing whether it shows work under way, which may have no progress to tell while it waits: it stays until
 * the work ends.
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
    val isOngoing: Boolean = progress != null,
    val timeout: Duration? = null,
)

/** How far the work got: [done] of [total], or of an unknown amount while [total] is 0. */
data class NotificationProgress(val done: Int, val total: Int)

enum class NotificationUrgency {
    /** Shown quietly, as progress is: listed, without popping up if avoidable. */
    Low,
    Normal,
}

class NotificationAction(val label: String, val response: NotificationResponse)

sealed interface NotificationResponse {
    /**
     * An answer told by data alone, so it still answers after the app's process that posted it has ended: Android's
     * notification intents carry it, and the desktop records it beside what shows and answers it in a later run.
     */
    @Serializable
    sealed interface Durable : NotificationResponse

    /** Brings the app forward and opens [destination] in it. */
    @Serializable
    data class Open(val destination: HomeDestination) : Durable

    /** Opens [url] in the browser, or the app that takes such links, rather than in this app. */
    @Serializable
    data class OpenLink(val url: String) : Durable

    /** Opens the file at [path] in the app the user has for files of [mimeType], rather than in this app. */
    @Serializable
    data class OpenFile(val path: String, val mimeType: String) : Durable

    /**
     * Hands the document at [uri] to another app the user picks, through the platform's share sheet. A platform without
     * one leaves out what would answer this.
     */
    @Serializable
    data class Share(val uri: String, val mimeType: String) : Durable

    /** Brings the app forward and runs [action] in it, such as asking a question over what it shows. */
    class Show(val action: () -> Unit) : NotificationResponse

    /** Runs [action] and leaves the app as it is, such as for stopping the work a notification shows. */
    class Run(val action: suspend () -> Unit) : NotificationResponse

    /**
     * Carries out [command] and leaves the app as it is. Unlike [Run], it is [Durable], as a notification of what an
     * update found stays long after the update.
     */
    @Serializable
    data class Apply(val command: NotificationCommand) : Durable
}
