package eu.kanade.tachiyomi.ui.download.notification

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.chapterwork.EntryChapterWorkHold
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationChapter
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter
import app.katari.entry.interactions.chapterwork.EntryChapterWorkWaiting
import app.katari.notification.AppNotificationKind
import app.katari.platform.presentation.platformPresentation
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
import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel_all
import tachiyomi.i18n.action_pause
import tachiyomi.i18n.action_resume
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.translate_notifier_paused
import tachiyomi.i18n.translate_notifier_title
import tachiyomi.i18n.translate_waiting_for_charger

/**
 * Background translation's notifications, which open the download queue: the progress, with Pause and Cancel all,
 * showing the chapter being translated or what the queue waits for; and the paused queue, with Resume and Cancel all.
 * The chapter stays out where the user hides notification content.
 */
@Inject
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class PostedEntryTranslateNotifications(
    private val context: PlatformContext,
    private val notifications: NotificationPoster,
    private val securityPreferences: SecurityPreferences,
) : EntryChapterWorkNotificationPresenter {
    override fun showProgress(chapter: EntryChapterWorkNotificationChapter?, waiting: EntryChapterWorkHold?) {
        notifications.post(PROGRESS, progress(chapter, waiting?.waiting))
    }

    override fun withdrawProgress() {
        notifications.withdraw(PROGRESS)
    }

    override fun showPaused(kind: EntryChapterWorkKind) {
        notifications.post(
            PAUSED,
            AppNotification(
                kind = AppNotificationKind.TRANSLATION_PROGRESS,
                title = context.stringResource(MR.strings.translate_notifier_paused),
                onClick = NotificationResponse.Open(HomeDestination.DownloadQueue),
                actions = listOf(
                    NotificationAction(
                        context.stringResource(MR.strings.action_resume),
                        NotificationResponse.Apply(NotificationCommand.ResumeTranslations),
                    ),
                    cancelAll(),
                ),
            ),
        )
    }

    override fun withdrawPaused(kind: EntryChapterWorkKind) {
        notifications.withdraw(PAUSED)
    }

    /** What shows while the translation work starts, until its first progress replaces it under the same key. */
    fun starting() = progress(chapter = null, waiting = null)

    private fun progress(chapter: EntryChapterWorkNotificationChapter?, waiting: EntryChapterWorkWaiting?) =
        AppNotification(
            kind = AppNotificationKind.TRANSLATION_PROGRESS,
            title = context.stringResource(MR.strings.translate_notifier_title),
            body = when {
                waiting != null -> context.stringResource(waiting.text)
                chapter != null && !securityPreferences.hideNotificationContent.get() ->
                    "${chapter.entryTitle} · ${chapter.chapterName}"
                else -> null
            },
            // While the run waits it is still under way, so it keeps the progress of an unknown amount and stays
            progress = when {
                waiting != null || chapter == null -> NotificationProgress(0, 0)
                else -> NotificationProgress(chapter.progress.done, chapter.progress.total)
            },
            urgency = NotificationUrgency.Low,
            onClick = NotificationResponse.Open(HomeDestination.DownloadQueue),
            actions = listOf(
                NotificationAction(
                    context.stringResource(MR.strings.action_pause),
                    NotificationResponse.Apply(NotificationCommand.PauseTranslations),
                ),
                cancelAll(),
            ),
        )

    private fun cancelAll() = NotificationAction(
        context.stringResource(MR.strings.action_cancel_all),
        NotificationResponse.Apply(NotificationCommand.CancelTranslations),
    )

    private val EntryChapterWorkWaiting.text
        get() = when (this) {
            EntryChapterWorkWaiting.Charger -> MR.strings.translate_waiting_for_charger
            EntryChapterWorkWaiting.Wifi -> platformPresentation.translateWaitsForUnmeteredLabel
        }

    companion object {
        val PROGRESS = NotificationKey("translation-progress")
        private val PAUSED = NotificationKey("translation-paused")
    }
}
