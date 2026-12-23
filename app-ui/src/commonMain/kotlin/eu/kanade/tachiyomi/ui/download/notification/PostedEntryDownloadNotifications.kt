package eu.kanade.tachiyomi.ui.download.notification

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadEntryIdentity
import app.katari.entry.interactions.download.EntryDownloadErrorNotification
import app.katari.entry.interactions.download.EntryDownloadNotificationPresenter
import app.katari.entry.interactions.download.EntryDownloadProgressNotification
import app.katari.notification.AppNotificationKind
import app.katari.profiles.core.ProfileManager
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationAction
import app.katari.ui.notification.NotificationCommand
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationProgress
import app.katari.ui.notification.NotificationResponse
import app.katari.ui.notification.NotificationUrgency
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.download.DownloadFailureMessages
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel_all
import tachiyomi.i18n.action_pause
import tachiyomi.i18n.action_resume
import tachiyomi.i18n.action_show_manga
import tachiyomi.i18n.download_notifier_download_paused
import tachiyomi.i18n.download_notifier_downloader_title
import tachiyomi.i18n.download_notifier_unknown_error
import tachiyomi.i18n.paused
import tachiyomi.i18n.platform.stringResource
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * The download queue's notifications: the progress, replaced in place and opening the queue, with Pause, Cancel all
 * and Show entry; the paused queue, with Resume and Cancel all; and the failures and warnings of single downloads.
 * Titles and texts stay out where their profile hides notification content.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class PostedEntryDownloadNotifications(
    private val context: PlatformContext,
    private val notifications: NotificationPoster,
    private val profileManager: ProfileManager,
    private val failureMessages: DownloadFailureMessages,
    @AppCoroutineScope private val scope: CoroutineScope,
) : EntryDownloadNotificationPresenter {
    // False until the first progress after a pause or completion, which then takes the paused notification away
    private var showingProgress = false
    private var lastProgressShown: TimeSource.Monotonic.ValueTimeMark? = null
    private var lastProgress: EntryDownloadProgressNotification? = null

    // A progress held back by the interval, posted once it ends unless a later one, a pause or the end comes first
    private var heldProgress: Job? = null

    // The queue reports every page or segment, and its state again for changes the notification doesn't show; repeats
    // are skipped, and updates closer together than the eye follows wait, except the first of each download
    @Synchronized
    override fun showProgress(content: EntryDownloadProgressNotification) {
        if (!showingProgress) {
            notifications.withdraw(PAUSED)
            showingProgress = true
        }
        val last = lastProgressShown
        val previous = lastProgress
        heldProgress?.cancel()
        heldProgress = null
        if (content == previous) return
        if (content.title == previous?.title && last != null && last.elapsedNow() < PROGRESS_INTERVAL) {
            heldProgress = scope.launch {
                delay(PROGRESS_INTERVAL - last.elapsedNow())
                // A later progress or the queue's end cancels this one under the same lock, even once its wait is over
                synchronized(this@PostedEntryDownloadNotifications) {
                    if (isActive) {
                        heldProgress = null
                        postProgress(content)
                    }
                }
            }
            return
        }
        postProgress(content)
    }

    private fun postProgress(content: EntryDownloadProgressNotification) {
        lastProgressShown = TimeSource.Monotonic.markNow()
        lastProgress = content
        val hideContent = profileManager.hidesNotificationContent(content.destination.profileId)
        notifications.post(
            PROGRESS,
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_PROGRESS,
                title = if (hideContent) content.hiddenTitle ?: downloader() else content.title,
                body = content.text.takeUnless { hideContent },
                progress = if (content.indeterminate) {
                    NotificationProgress(0, 0)
                } else {
                    NotificationProgress(content.current.coerceIn(0, content.maximum), content.maximum)
                },
                urgency = NotificationUrgency.Low,
                onClick = NotificationResponse.Open(HomeDestination.Queues),
                actions = listOf(
                    NotificationAction(
                        context.stringResource(MR.strings.action_pause),
                        NotificationResponse.Apply(NotificationCommand.PauseDownloads),
                    ),
                    cancelAll(),
                    showEntry(content.destination),
                ),
            ),
        )
    }

    @Synchronized
    override fun showPaused() {
        endProgress()
        notifications.post(
            PAUSED,
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_PROGRESS,
                title = context.stringResource(MR.strings.paused),
                body = context.stringResource(MR.strings.download_notifier_download_paused),
                onClick = NotificationResponse.Open(HomeDestination.Queues),
                actions = listOf(
                    NotificationAction(
                        context.stringResource(MR.strings.action_resume),
                        NotificationResponse.Apply(NotificationCommand.ResumeDownloads),
                    ),
                    cancelAll(),
                ),
            ),
        )
    }

    @Synchronized
    override fun onComplete() {
        endProgress()
        notifications.withdraw(PAUSED)
    }

    override fun showError(content: EntryDownloadErrorNotification) {
        val hideContent = profileManager.hidesNotificationContent(content.destination.profileId)
        notifications.post(
            ERROR,
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_ERRORS,
                title = content.title.takeUnless { hideContent } ?: downloader(),
                body = if (hideContent) {
                    context.stringResource(MR.strings.download_notifier_unknown_error)
                } else {
                    failureMessages.message(context, content.failure)
                },
                onClick = NotificationResponse.Open(HomeDestination.Queues),
                actions = listOf(showEntry(content.destination)),
            ),
        )
    }

    override fun showWarning(reason: String, timeoutMillis: Long?, helpUrl: String?) {
        notifications.post(
            ERROR,
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_ERRORS,
                title = downloader(),
                body = reason,
                onClick = helpUrl?.let(NotificationResponse::OpenLink)
                    ?: NotificationResponse.Open(HomeDestination.Queues),
                timeout = timeoutMillis?.milliseconds,
            ),
        )
    }

    /** What shows while the queue's work starts, until its first progress replaces it under the same key. */
    fun starting() = AppNotification(
        kind = AppNotificationKind.DOWNLOAD_PROGRESS,
        title = downloader(),
        progress = NotificationProgress(0, 0),
        urgency = NotificationUrgency.Low,
        onClick = NotificationResponse.Open(HomeDestination.Queues),
    )

    private fun endProgress() {
        heldProgress?.cancel()
        heldProgress = null
        showingProgress = false
        lastProgressShown = null
        lastProgress = null
        notifications.withdraw(PROGRESS)
    }

    private fun downloader() = context.stringResource(MR.strings.download_notifier_downloader_title)

    private fun cancelAll() = NotificationAction(
        context.stringResource(MR.strings.action_cancel_all),
        NotificationResponse.Apply(NotificationCommand.CancelDownloads),
    )

    private fun showEntry(destination: EntryDownloadEntryIdentity) = NotificationAction(
        context.stringResource(MR.strings.action_show_manga),
        NotificationResponse.Open(HomeDestination.Entry(destination.profileId, destination.entryId)),
    )

    companion object {
        val PROGRESS = NotificationKey("download-progress")
        private val PAUSED = NotificationKey("download-paused")
        private val ERROR = NotificationKey("download-error")
        private val PROGRESS_INTERVAL = 500.milliseconds
    }
}
