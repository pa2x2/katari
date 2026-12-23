package app.katari.entry.interactions.download

/**
 * Shows the download queue's notifications: one for progress, replaced in place and by what the queue waits for, one
 * while the queue is paused, one for the downloads that failed, and the warnings. The app implements it, as
 * notifications are posted from there.
 */
interface EntryDownloadNotificationPresenter {
    suspend fun showProgress(content: EntryDownloadProgressNotification)

    fun showWaiting(content: EntryDownloadWaitingNotification)

    /** @param queue the profiles that have downloads in the queue. */
    fun showPaused(queue: Set<Long>)

    /** Takes away the progress, waiting and paused notifications, as nothing is left to download. */
    fun onComplete()

    /** @param failures every failed download in the queue, in its order. */
    suspend fun showFailures(failures: List<EntryDownloadFailureNotification>)

    fun withdrawFailures()

    /**
     * @param timeoutMillis how long the warning shows; null for as long as the platform keeps one.
     * @param helpUrl the page that explains the warning, which opening it shows; null to open the download queue.
     */
    fun showWarning(reason: String, timeoutMillis: Long? = null, helpUrl: String? = null)
}

/**
 * @param destination the entry the download belongs to, which the notification's action opens.
 * @param text what is downloading and how far it got; null where there is nothing to add to [title].
 * @param hiddenTitle what shows in place of [title] where notification content is hidden.
 * @param queue the profiles that have downloads in the queue.
 */
data class EntryDownloadProgressNotification(
    val destination: EntryDownloadEntryIdentity,
    val title: String,
    val text: String?,
    val maximum: Int,
    val current: Int,
    val indeterminate: Boolean = false,
    val hiddenTitle: String? = null,
    val queue: Set<Long> = setOf(destination.profileId),
)

/**
 * @param pending how many downloads wait.
 * @param queue the profiles that have downloads in the queue.
 */
data class EntryDownloadWaitingNotification(
    val waitingFor: EntryDownloadWait,
    val pending: Int,
    val queue: Set<Long>,
)

/**
 * @param destination the entry that failed, which the notification's action opens.
 * @param child the chapter that failed; null for a title that is always one chapter.
 */
data class EntryDownloadFailureNotification(
    val destination: EntryDownloadEntryIdentity,
    val title: String,
    val child: String?,
    val failure: EntryDownloadFailure,
)
