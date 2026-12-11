package app.katari.ui.notification

/**
 * What answering a notification does to the app's data, for [NotificationResponse.Apply]. Those about an entry name its
 * profile, as they can be answered whichever profile is active.
 */
sealed interface NotificationCommand {
    /**
     * Marks [childIds] consumed. They're new chapters or episodes of [entryId], the entry the library shows, which may
     * come from the titles merged into it.
     */
    data class MarkConsumed(val profileId: Long, val entryId: Long, val childIds: List<Long>) : NotificationCommand

    /** Downloads [childIds], new chapters or episodes of [entryId] as in [MarkConsumed]. */
    data class Download(val profileId: Long, val entryId: Long, val childIds: List<Long>) : NotificationCommand

    data object PauseTranslations : NotificationCommand

    data object ResumeTranslations : NotificationCommand

    data object CancelTranslations : NotificationCommand
}
