package app.katari.ui.notification

import kotlinx.serialization.Serializable

/**
 * What answering a notification does to the app's data, for [NotificationResponse.Apply]. Those about an entry name its
 * profile, as they can be answered whichever profile is active.
 */
@Serializable
sealed interface NotificationCommand {
    /**
     * Marks [childIds] consumed. They're new chapters or episodes of [entryId], the entry the library shows, which may
     * come from the titles merged into it.
     */
    @Serializable
    data class MarkConsumed(val profileId: Long, val entryId: Long, val childIds: List<Long>) : NotificationCommand

    /** Downloads [childIds], new chapters or episodes of [entryId] as in [MarkConsumed]. */
    @Serializable
    data class Download(val profileId: Long, val entryId: Long, val childIds: List<Long>) : NotificationCommand

    @Serializable
    data object PauseDownloads : NotificationCommand

    @Serializable
    data object ResumeDownloads : NotificationCommand

    /** Tries every failed download again. */
    @Serializable
    data object RetryDownloads : NotificationCommand

    /** Cancels the open profile's downloads. */
    @Serializable
    data object CancelDownloads : NotificationCommand

    /** Pauses one kind of background chapter work, named by its kind's id. */
    @Serializable
    data class PauseChapterWork(val kind: String) : NotificationCommand

    @Serializable
    data class ResumeChapterWork(val kind: String) : NotificationCommand

    @Serializable
    data class CancelChapterWork(val kind: String) : NotificationCommand

    /** Tries every failed chapter of the kind again, but for those that lack their download. */
    @Serializable
    data class RetryChapterWork(val kind: String) : NotificationCommand
}
