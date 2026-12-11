package app.katari.ui.notification

/**
 * What answering a notification does to the app's data, for [NotificationResponse.Apply]. Each names its profile, as
 * it can be answered whichever profile is active.
 */
sealed interface NotificationCommand {
    val profileId: Long

    /**
     * Marks [childIds] consumed. They're new chapters or episodes of [entryId], the entry the library shows, which may
     * come from the titles merged into it.
     */
    data class MarkConsumed(override val profileId: Long, val entryId: Long, val childIds: List<Long>) :
        NotificationCommand

    /** Downloads [childIds], new chapters or episodes of [entryId] as in [MarkConsumed]. */
    data class Download(override val profileId: Long, val entryId: Long, val childIds: List<Long>) :
        NotificationCommand
}
