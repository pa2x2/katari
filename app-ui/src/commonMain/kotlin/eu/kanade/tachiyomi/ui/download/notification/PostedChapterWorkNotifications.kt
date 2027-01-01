package eu.kanade.tachiyomi.ui.download.notification

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailureNotificationChapter
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationChapter
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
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
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkFailureHelp
import eu.kanade.tachiyomi.ui.entry.chapterwork.ChapterWorkPresentation
import eu.kanade.tachiyomi.ui.entry.chapterwork.failureText
import eu.kanade.tachiyomi.ui.entry.chapterwork.help
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel_all
import tachiyomi.i18n.action_pause
import tachiyomi.i18n.action_resume
import tachiyomi.i18n.action_retry
import tachiyomi.i18n.action_retry_all
import tachiyomi.i18n.action_show_manga
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine

/**
 * Background chapter work's notifications, which open their kind's queue: the progress, with Pause and Cancel all for
 * the kind it shows, naming the chapter being worked on or what the queue waits for; one for each paused kind, with
 * Resume and Cancel all; and each kind's failed chapters together. Chapters stay out where their profile hides
 * notification content, and failures that belong to one of several profiles name it.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class PostedChapterWorkNotifications(
    private val context: PlatformContext,
    private val notifications: NotificationPoster,
    private val profileManager: ProfileManager,
    presentations: Set<ChapterWorkPresentation>,
) : EntryChapterWorkNotificationPresenter {
    private val presentations = presentations.sortedBy { it.order }

    override fun showProgress(
        kind: EntryChapterWorkKind,
        chapter: EntryChapterWorkNotificationChapter?,
        waiting: EntryChapterWorkWaiting?,
    ) {
        notifications.post(PROGRESS, progress(presentation(kind), chapter, waiting))
    }

    override fun withdrawProgress() {
        notifications.withdraw(PROGRESS)
    }

    override fun showPaused(kind: EntryChapterWorkKind) {
        val presentation = presentation(kind)
        notifications.post(
            paused(kind),
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_PROCESSING,
                title = context.stringResource(presentation.pausedTitle),
                onClick = openQueue(kind),
                actions = listOf(
                    NotificationAction(
                        context.stringResource(MR.strings.action_resume),
                        NotificationResponse.Apply(NotificationCommand.ResumeChapterWork(kind.id)),
                    ),
                    cancelAll(kind),
                ),
            ),
        )
    }

    override fun withdrawPaused(kind: EntryChapterWorkKind) {
        notifications.withdraw(paused(kind))
    }

    override suspend fun showFailures(
        kind: EntryChapterWorkKind,
        failures: List<EntryChapterWorkFailureNotificationChapter>,
    ) {
        val presentation = presentation(kind)
        val single = failures.singleOrNull()
        val named = failures.filterNot { profileManager.hidesNotificationContent(it.profileId) }
        val profileId = failures.map { it.profileId }.distinct().singleOrNull()
        // Those that need settling with the user first would fail again
        val retry = NotificationResponse.Apply(NotificationCommand.RetryChapterWork(kind.id))
            .takeIf { failures.any { it.failure.help == ChapterWorkFailureHelp.Retry } }
        notifications.post(
            failed(kind),
            AppNotification(
                kind = AppNotificationKind.DOWNLOAD_ERRORS,
                title = if (single != null) {
                    context.stringResource(presentation.failedReason)
                } else {
                    context.pluralStringResource(presentation.failedCount, failures.size, failures.size)
                },
                body = context.failureLines(
                    named.map {
                        FailureLine(it.entryTitle, it.chapterName, presentation.failureText(context, it.failure))
                    },
                    count = failures.size,
                ),
                subtitle = profileId?.let { profileManager.notificationLabel(it) },
                onClick = openQueue(kind, profileId),
                actions = listOfNotNull(
                    retry?.let {
                        val label = if (single != null) MR.strings.action_retry else MR.strings.action_retry_all
                        NotificationAction(context.stringResource(label), it)
                    },
                    single?.let {
                        NotificationAction(
                            context.stringResource(MR.strings.action_show_manga),
                            NotificationResponse.Open(HomeDestination.Entry(it.profileId, it.entryId)),
                        )
                    },
                ),
            ),
        )
    }

    override fun withdrawFailures(kind: EntryChapterWorkKind) {
        notifications.withdraw(failed(kind))
    }

    /**
     * What shows while the work starts, until its first progress replaces it under the same key. The kind isn't known
     * yet, so it is the first kind's.
     */
    fun starting() = progress(presentations.first(), chapter = null, waiting = null)

    private fun progress(
        presentation: ChapterWorkPresentation,
        chapter: EntryChapterWorkNotificationChapter?,
        waiting: EntryChapterWorkWaiting?,
    ) = AppNotification(
        kind = AppNotificationKind.DOWNLOAD_PROCESSING,
        title = context.stringResource(presentation.progressTitle),
        body = when {
            waiting != null -> context.stringResource(presentation.waitingLabel(waiting))
            chapter != null && !profileManager.hidesNotificationContent(chapter.profileId) ->
                listOfNotNull(chapter.entryTitle, chapter.chapterName).joinToLine()
            else -> null
        },
        // While the run waits it is still under way, so it shows progress of an unknown amount rather than none.
        progress = when {
            waiting != null || chapter == null -> NotificationProgress(0, 0)
            else -> NotificationProgress(chapter.progress.done, chapter.progress.total)
        },
        urgency = NotificationUrgency.Low,
        onClick = openQueue(presentation.feature.kind),
        actions = listOf(
            NotificationAction(
                context.stringResource(MR.strings.action_pause),
                NotificationResponse.Apply(NotificationCommand.PauseChapterWork(presentation.feature.kind.id)),
            ),
            cancelAll(presentation.feature.kind),
        ),
    )

    private fun openQueue(kind: EntryChapterWorkKind, profileId: Long? = null) =
        NotificationResponse.Open(HomeDestination.ChapterWorkQueue(kind.id, profileId))

    private fun cancelAll(kind: EntryChapterWorkKind) = NotificationAction(
        context.stringResource(MR.strings.action_cancel_all),
        NotificationResponse.Apply(NotificationCommand.CancelChapterWork(kind.id)),
    )

    private fun presentation(kind: EntryChapterWorkKind) = presentations.first { it.feature.kind == kind }

    companion object {
        val PROGRESS = NotificationKey("chapter-work-progress")

        private fun paused(kind: EntryChapterWorkKind) = NotificationKey("${kind.id}-paused")

        private fun failed(kind: EntryChapterWorkKind) = NotificationKey("${kind.id}-failures")
    }
}
