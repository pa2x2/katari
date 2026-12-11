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

    @Serializable
    data object CancelDownloads : NotificationCommand

    @Serializable
    data object PauseTranslations : NotificationCommand

    @Serializable
    data object ResumeTranslations : NotificationCommand

    @Serializable
    data object CancelTranslations : NotificationCommand
}
