package app.katari.sync.ui.notice

import app.katari.core.platform.PlatformContext
import app.katari.notification.AppNotificationKind
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.localsource.send.LocalSending
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.client.trigger.SyncBackgroundWork
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationProgress
import app.katari.ui.notification.NotificationResponse
import app.katari.ui.notification.NotificationUrgency
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import okhttp3.HttpUrl
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine

/**
 * Sync's notifications (D028): questions waiting and sync having stopped, each shown in place of the one before it,
 * and download requests from other devices that couldn't be carried out, one per entry. Tapping a question
 * notification opens the questions, a download request's its entry, the others the Sync page. Progress posts none,
 * except a long run's ([SyncBackgroundWork.longRun]) and that of sending local titles
 * ([SyncBackgroundWork.sendLocalTitles]), which the platform's work for them shows while it goes.
 */
@Inject
class SyncNotifications(private val context: PlatformContext, private val notifications: NotificationPoster) {
    fun showQuestions(count: Int) {
        notifications.post(
            QUESTIONS,
            AppNotification(
                kind = AppNotificationKind.SYNC,
                title = context.stringResource(MR.strings.sync_title),
                body = context.pluralStringResource(MR.plurals.sync_questions_waiting, count, count),
                onClick = NotificationResponse.Open(HomeDestination.SyncQuestions),
            ),
        )
    }

    fun withdrawQuestions() = notifications.withdraw(QUESTIONS)

    /** [server] is the server synced with, null when it isn't known. */
    fun showStopped(reason: SyncStop, server: HttpUrl?) {
        val ended = server?.let { context.stringResource(MR.strings.sync_ended_text, it.host) }
        val (title, body) = when (reason) {
            SyncStop.REMOVED -> context.stringResource(MR.strings.sync_removed_title) to ended
            SyncStop.ACCOUNT_DISABLED ->
                context.stringResource(MR.strings.sync_account_disabled_title) to
                    context.stringResource(MR.strings.sync_account_disabled_text)
            SyncStop.SERVER_RESET ->
                context.stringResource(MR.strings.sync_status_server_reset) to
                    context.stringResource(MR.strings.sync_notification_reset_text)
            SyncStop.APP_TOO_OLD ->
                context.stringResource(MR.strings.sync_status_app_too_old) to
                    context.stringResource(MR.strings.sync_server_needs_newer_app)
            SyncStop.SERVER_TOO_OLD ->
                context.stringResource(MR.strings.sync_status_server_too_old, server?.host.orEmpty()) to
                    context.stringResource(MR.strings.sync_server_needs_update)
            SyncStop.SIGN_IN_AGAIN -> context.stringResource(MR.strings.sync_title) to
                context.stringResource(MR.strings.sync_status_sign_in_again)
        }
        notifications.post(
            STOPPED,
            AppNotification(
                kind = AppNotificationKind.SYNC,
                title = title,
                body = body,
                onClick = NotificationResponse.Open(HomeDestination.SyncPage),
            ),
        )
    }

    fun withdrawStopped() = notifications.withdraw(STOPPED)

    /** A test message came from the device named [from], null when the account didn't list it. */
    fun showTestMessage(from: String?) {
        val device = from ?: context.stringResource(MR.strings.sync_unknown_device)
        notifications.post(
            TEST_MESSAGE,
            AppNotification(
                kind = AppNotificationKind.SYNC,
                title = context.stringResource(MR.strings.sync_title),
                body = context.stringResource(MR.strings.sync_test_message_received, device),
                onClick = NotificationResponse.Open(HomeDestination.SyncPage),
            ),
        )
    }

    fun showDownloadRequestFailed(failure: DownloadRequestFailure) {
        val from = failure.from ?: context.stringResource(MR.strings.another_device)
        val chapters = failure.chapters.singleOrNull() ?: context.pluralStringResource(
            MR.plurals.name_and_more,
            failure.chapters.size - 1,
            failure.chapters.first(),
            failure.chapters.size - 1,
        )
        val text = when (failure.reason) {
            DownloadRequestFailure.Reason.SOURCE_MISSING -> MR.strings.sync_download_request_missing_source
            DownloadRequestFailure.Reason.CHAPTERS_GONE -> MR.strings.sync_download_request_missing_chapters
        }
        notifications.post(
            NotificationKey(DOWNLOAD_REQUEST, "${failure.entryId}"),
            AppNotification(
                kind = AppNotificationKind.SYNC,
                title = context.stringResource(MR.strings.sync_download_request_failed_title, failure.title),
                body = context.stringResource(text, from, chapters, failure.sourceName),
                onClick = NotificationResponse.Open(HomeDestination.Entry(failure.profileId, failure.entryId)),
            ),
        )
    }

    /** What a long run shows for [status], or before it has reported when [status] is null, under [LONG_RUN]. */
    fun longRun(status: SyncStatus?): AppNotification {
        val (title, server, percent) = SyncLongRunNotice.of(status)
        return AppNotification(
            kind = AppNotificationKind.SYNC_PROGRESS,
            title = context.stringResource(title),
            body = when {
                server != null && percent != null ->
                    joinToLine(server, context.stringResource(MR.strings.percent, percent))
                else -> server
            },
            progress = NotificationProgress(percent ?: 0, if (percent != null) PERCENT else 0),
            urgency = NotificationUrgency.Low,
            onClick = NotificationResponse.Open(HomeDestination.SyncPage),
        )
    }

    fun showLongRun(status: SyncStatus) = notifications.post(LONG_RUN, longRun(status))

    fun withdrawLongRun() = notifications.withdraw(LONG_RUN)

    /** What sending local titles shows for how far it got, [sending], under [LOCAL_TITLES]. */
    fun localTitles(sending: LocalSending): AppNotification {
        val percent = sending.percent
        return AppNotification(
            kind = AppNotificationKind.SYNC_PROGRESS,
            title = context.pluralStringResource(
                MR.plurals.sync_local_source_sending,
                sending.titles,
                sending.titles,
            ),
            body = context.stringResource(MR.strings.percent, percent),
            progress = NotificationProgress(percent, PERCENT),
            urgency = NotificationUrgency.Low,
            onClick = NotificationResponse.Open(HomeDestination.SyncPage),
        )
    }

    fun showLocalTitles(sending: LocalSending) = notifications.post(LOCAL_TITLES, localTitles(sending))

    fun withdrawLocalTitles() = notifications.withdraw(LOCAL_TITLES)

    companion object {
        val LONG_RUN = NotificationKey("sync-long-run")
        val LOCAL_TITLES = NotificationKey("sync-local-titles")

        private const val DOWNLOAD_REQUEST = "sync-download-request"
        private val QUESTIONS = NotificationKey("sync-questions")
        private val STOPPED = NotificationKey("sync-stopped")
        private val TEST_MESSAGE = NotificationKey("sync-test-message")
        private const val PERCENT = 100
    }
}
