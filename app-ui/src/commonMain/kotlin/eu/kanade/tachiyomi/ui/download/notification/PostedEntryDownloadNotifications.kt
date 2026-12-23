package eu.kanade.tachiyomi.ui.download.notification

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.download.EntryDownloadEntryIdentity
import app.katari.entry.interactions.download.EntryDownloadFailureNotification
import app.katari.entry.interactions.download.EntryDownloadNotificationPresenter
import app.katari.entry.interactions.download.EntryDownloadProgressNotification
import app.katari.entry.interactions.download.EntryDownloadWaitingNotification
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
import eu.kanade.tachiyomi.ui.download.label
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
import tachiyomi.i18n.action_retry_all
import tachiyomi.i18n.action_show_manga
import tachiyomi.i18n.and_more
import tachiyomi.i18n.download_notifier_download_paused
import tachiyomi.i18n.download_notifier_downloader_title
import tachiyomi.i18n.download_notifier_unknown_error
import tachiyomi.i18n.downloads_failed
import tachiyomi.i18n.list_pair
import tachiyomi.i18n.name_value
import tachiyomi.i18n.paused
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.queues_remaining
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * The download queue's notifications: the progress, replaced in place and opening the queue, with Pause, Cancel all
 * and Show entry, or what the queue waits for, with Pause and Cancel all; the paused queue, with Resume and Cancel all;
 * the failed downloads together; and warnings. Titles and texts stay out where their profile hides notification
 * content, and what belongs to one of several profiles names it.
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
    // Null until the first progress or wait after a pause or completion, which then takes the paused notification away
    private var shownWork: AppNotification? = null
    private var lastProgressShown: TimeSource.Monotonic.ValueTimeMark? = null
    private var lastProgress: EntryDownloadProgressNotification? = null

    // A progress held back by the interval, posted once it ends unless a later one, a pause or the end comes first
    private var heldProgress: Job? = null

    // The queue reports every page or segment, and its state again for changes the notification doesn't show; repeats
    // are skipped, and updates closer together than the eye follows wait, except the first of each download
    override suspend fun showProgress(content: EntryDownloadProgressNotification) {
        showProgress(content, profileManager.notificationLabel(content.destination.profileId))
    }

    @Synchronized
    private fun showProgress(content: EntryDownloadProgressNotification, profile: String?) {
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
                        postProgress(content, profile)
                    }
                }
            }
            return
        }
        postProgress(content, profile)
    }

    private fun postProgress(content: EntryDownloadProgressNotification, profile: String?) {
        lastProgressShown = TimeSource.Monotonic.markNow()
        lastProgress = content
        val hideContent = profileManager.hidesNotificationContent(content.destination.profileId)
        postWork(
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_PROGRESS,
                title = if (hideContent) content.hiddenTitle ?: downloader() else content.title,
                body = content.text.takeUnless { hideContent },
                subtitle = profile,
                progress = if (content.indeterminate) {
                    NotificationProgress(0, 0)
                } else {
                    NotificationProgress(content.current.coerceIn(0, content.maximum), content.maximum)
                },
                urgency = NotificationUrgency.Low,
                onClick = NotificationResponse.Open(HomeDestination.Queues),
                actions = listOfNotNull(pause(), cancelAll(content.queue), showEntry(content.destination)),
            ),
        )
    }

    @Synchronized
    override fun showWaiting(content: EntryDownloadWaitingNotification) {
        forgetProgress()
        postWork(
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_PROGRESS,
                title = downloader(),
                body = listOf(
                    context.stringResource(content.waitingFor.label),
                    context.pluralStringResource(MR.plurals.queues_remaining, content.pending, content.pending),
                ).joinToString(" • "),
                urgency = NotificationUrgency.Low,
                onClick = NotificationResponse.Open(HomeDestination.Queues),
                actions = listOfNotNull(pause(), cancelAll(content.queue)),
                isOngoing = true,
            ),
        )
    }

    private fun postWork(notification: AppNotification) {
        if (shownWork == null) notifications.withdraw(PAUSED)
        shownWork = notification
        notifications.post(PROGRESS, notification)
    }

    @Synchronized
    override fun showPaused(queue: Set<Long>) {
        endWork()
        notifications.post(
            PAUSED,
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_PROGRESS,
                title = context.stringResource(MR.strings.paused),
                body = context.stringResource(MR.strings.download_notifier_download_paused),
                onClick = NotificationResponse.Open(HomeDestination.Queues),
                actions = listOfNotNull(
                    NotificationAction(
                        context.stringResource(MR.strings.action_resume),
                        NotificationResponse.Apply(NotificationCommand.ResumeDownloads),
                    ),
                    cancelAll(queue),
                ),
            ),
        )
    }

    @Synchronized
    override fun onComplete() {
        endWork()
        notifications.withdraw(PAUSED)
    }

    override suspend fun showFailures(failures: List<EntryDownloadFailureNotification>) {
        val single = failures.singleOrNull()
        val named = failures.filterNot { profileManager.hidesNotificationContent(it.destination.profileId) }
        val profile = failures.map { it.destination.profileId }.distinct().singleOrNull()
            ?.let { profileManager.notificationLabel(it) }
        notifications.post(
            FAILURES,
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_ERRORS,
                title = when {
                    single == null ->
                        context.pluralStringResource(MR.plurals.downloads_failed, failures.size, failures.size)
                    named.isEmpty() -> downloader()
                    else -> listOfNotNull(single.title, single.child).joinToString(": ")
                },
                body = when {
                    single == null -> failureLines(named, count = failures.size)
                    named.isEmpty() -> context.stringResource(MR.strings.download_notifier_unknown_error)
                    else -> failureMessages.message(context, single.failure)
                },
                subtitle = profile,
                onClick = NotificationResponse.Open(HomeDestination.Queues),
                actions = listOf(
                    if (single == null) {
                        NotificationAction(
                            context.stringResource(MR.strings.action_retry_all),
                            NotificationResponse.Apply(NotificationCommand.RetryDownloads),
                        )
                    } else {
                        showEntry(single.destination)
                    },
                ),
            ),
        )
    }

    /** The first of the failures that may be [named], and how many of all [count] they leave out; null for none. */
    private fun failureLines(named: List<EntryDownloadFailureNotification>, count: Int): String? {
        if (named.isEmpty()) return null
        val lines = named.take(MAX_FAILURE_LINES).map { failure ->
            val what = failure.child
                ?.let { context.stringResource(MR.strings.list_pair, failure.title, it) }
                ?: failure.title
            context.stringResource(MR.strings.name_value, what, failureMessages.message(context, failure.failure))
        }
        val left = count - lines.size
        return (lines + listOfNotNull(left.takeIf { it > 0 }?.let(::andMore))).joinToString("\n")
    }

    private fun andMore(count: Int) = context.pluralStringResource(MR.plurals.and_more, count, count)

    override fun withdrawFailures() {
        notifications.withdraw(FAILURES)
    }

    override fun showWarning(reason: String, timeoutMillis: Long?, helpUrl: String?) {
        notifications.post(
            WARNING,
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

    /**
     * What the queue's work shows as it starts: what already shows, such as what the queue waits for, or a stand-in
     * its first progress replaces under the same key.
     */
    fun starting(): AppNotification = shownWork ?: AppNotification(
        kind = AppNotificationKind.DOWNLOAD_PROGRESS,
        title = downloader(),
        progress = NotificationProgress(0, 0),
        urgency = NotificationUrgency.Low,
        onClick = NotificationResponse.Open(HomeDestination.Queues),
    )

    /** Posts what the queue's work shows now again; nothing while there is none. */
    @Synchronized
    fun repostWork() {
        shownWork?.let { notifications.post(PROGRESS, it) }
    }

    private fun endWork() {
        forgetProgress()
        shownWork = null
        notifications.withdraw(PROGRESS)
    }

    private fun forgetProgress() {
        heldProgress?.cancel()
        heldProgress = null
        lastProgressShown = null
        lastProgress = null
    }

    private fun pause() = NotificationAction(
        context.stringResource(MR.strings.action_pause),
        NotificationResponse.Apply(NotificationCommand.PauseDownloads),
    )

    private fun downloader() = context.stringResource(MR.strings.download_notifier_downloader_title)

    // The open profile may not cancel what a locked one has queued
    private fun cancelAll(queue: Set<Long>) = NotificationAction(
        context.stringResource(MR.strings.action_cancel_all),
        NotificationResponse.Apply(NotificationCommand.CancelDownloads),
    ).takeUnless { queue.all(profileManager::isLockedAway) }

    private fun showEntry(destination: EntryDownloadEntryIdentity) = NotificationAction(
        context.stringResource(MR.strings.action_show_manga),
        NotificationResponse.Open(HomeDestination.Entry(destination.profileId, destination.entryId)),
    )

    companion object {
        val PROGRESS = NotificationKey("download-progress")
        private val PAUSED = NotificationKey("download-paused")
        private val FAILURES = NotificationKey("download-failures")
        private val WARNING = NotificationKey("download-warning")
        private const val MAX_FAILURE_LINES = 4
        private val PROGRESS_INTERVAL = 500.milliseconds
    }
}
