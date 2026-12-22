package app.katari.sourcemigration.work

import app.katari.core.platform.PlatformContext
import app.katari.notification.AppNotificationKind
import app.katari.sourcemigration.session.model.SourceMigrationItemState
import app.katari.sourcemigration.session.model.SourceMigrationSession
import app.katari.sourcemigration.session.model.SourceMigrationSessionId
import app.katari.ui.notification.AppNotification
import app.katari.ui.notification.NotificationAction
import app.katari.ui.notification.NotificationKey
import app.katari.ui.notification.NotificationPoster
import app.katari.ui.notification.NotificationProgress
import app.katari.ui.notification.NotificationResponse
import app.katari.ui.notification.NotificationUrgency
import dev.icerock.moko.resources.StringResource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.ui.main.destination.HomeDestination
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_pause
import tachiyomi.i18n.platform.pluralStringResource
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.series_joined_library
import tachiyomi.i18n.series_moved_to
import tachiyomi.i18n.series_not_moved
import tachiyomi.i18n.series_not_moved_retry
import tachiyomi.i18n.series_not_moved_to
import tachiyomi.i18n.sourceMigration_discoveryProgress
import tachiyomi.i18n.sourceMigration_findingReplacements
import tachiyomi.i18n.sourceMigration_notification_completeText
import tachiyomi.i18n.sourceMigration_notification_completeTitle
import tachiyomi.i18n.sourceMigration_notification_discoveryStarting
import tachiyomi.i18n.sourceMigration_notification_executionProgress
import tachiyomi.i18n.sourceMigration_notification_executionStarting
import tachiyomi.i18n.sourceMigration_notification_executionTitle
import tachiyomi.i18n.sourceMigration_notification_reviewReadyText
import tachiyomi.i18n.sourceMigration_notification_reviewReadyTitle

/**
 * A migration session's notifications: the progress of finding replacements and of migrating, which can pause it and
 * opens the session's review, then that the review is ready or the migration done. Nothing is posted for a session
 * whose review shows, since the review shows the same.
 */
@Inject
@SingleIn(AppScope::class)
class SourceMigrationNotifier(
    private val context: PlatformContext,
    private val poster: NotificationPoster,
    private val visibility: SourceMigrationReviewVisibility,
    // Lazy, as the scheduler starts the work that posts these
    private val scheduler: Lazy<SourceMigrationWorkScheduler>,
) {
    fun discoveryProgress(sessionId: SourceMigrationSessionId, completed: Int, total: Int) = progress(
        sessionId,
        MR.strings.sourceMigration_findingReplacements,
        if (total > 0) {
            context.stringResource(MR.strings.sourceMigration_discoveryProgress, completed, total)
        } else {
            context.stringResource(MR.strings.sourceMigration_notification_discoveryStarting)
        },
        NotificationProgress(completed.coerceAtLeast(0), total.coerceAtLeast(0)),
    ) { scheduler.value.pauseDiscovery(sessionId) }

    fun executionProgress(sessionId: SourceMigrationSessionId, completed: Int, total: Int) = progress(
        sessionId,
        MR.strings.sourceMigration_notification_executionTitle,
        if (total > 0) {
            context.stringResource(MR.strings.sourceMigration_notification_executionProgress, completed, total)
        } else {
            context.stringResource(MR.strings.sourceMigration_notification_executionStarting)
        },
        NotificationProgress(completed.coerceAtLeast(0), total.coerceAtLeast(0)),
    ) { scheduler.value.pauseExecution(sessionId) }

    fun showDiscoveryProgress(sessionId: SourceMigrationSessionId, completed: Int, total: Int) =
        showProgress(sessionId, discoveryProgress(sessionId, completed, total))

    fun showExecutionProgress(sessionId: SourceMigrationSessionId, completed: Int, total: Int) =
        showProgress(sessionId, executionProgress(sessionId, completed, total))

    fun showReviewReady(sessionId: SourceMigrationSessionId, completed: Int) {
        showResult(
            sessionId,
            AppNotification(
                kind = AppNotificationKind.SOURCE_MIGRATION_COMPLETE,
                title = context.stringResource(MR.strings.sourceMigration_notification_reviewReadyTitle),
                body = context.stringResource(MR.strings.sourceMigration_notification_reviewReadyText, completed),
                onClick = NotificationResponse.Open(HomeDestination.SourceMigrationReview(sessionId)),
            ),
        )
    }

    /** Tells how the finished [session] went. */
    fun showExecutionComplete(session: SourceMigrationSession) {
        val extensionName = session.extensionName
        if (extensionName != null) {
            showSeriesMoved(session, extensionName)
            return
        }
        val executed = session.items.filter { it.included }
        val migrated = executed.count { it.isMoved }
        val attention = executed.count { it.state != SourceMigrationItemState.APPLIED }
        showResult(
            session.id,
            AppNotification(
                kind = AppNotificationKind.SOURCE_MIGRATION_COMPLETE,
                title = context.stringResource(MR.strings.sourceMigration_notification_completeTitle),
                body = context.stringResource(
                    MR.strings.sourceMigration_notification_completeText,
                    migrated,
                    attention,
                ),
            ),
        )
    }

    /**
     * An extension tries what it couldn't move again at every start, which is only told the first time. What was told
     * then stays for the person to open, as it opens the latest attempt.
     */
    private fun showSeriesMoved(session: SourceMigrationSession, extensionName: String) {
        val (moved, left) = session.items.partition { it.isMoved }
        if (moved.isEmpty() && left.none { it.executionAttempts <= 1 }) {
            poster.withdraw(progressKey(session.id))
            return
        }
        val joined = moved.count { it.joinsSeries }
        val title = if (moved.isEmpty()) {
            context.pluralStringResource(MR.plurals.series_not_moved_to, left.size, left.size, extensionName)
        } else {
            context.pluralStringResource(MR.plurals.series_moved_to, moved.size, moved.size, extensionName)
        }
        val body = if (moved.isEmpty()) {
            context.stringResource(MR.strings.series_not_moved_retry)
        } else {
            listOfNotNull(
                joined.takeIf { it > 0 }
                    ?.let { context.pluralStringResource(MR.plurals.series_joined_library, it, it) },
                left.size.takeIf { it > 0 }
                    ?.let { context.pluralStringResource(MR.plurals.series_not_moved, it, it) },
            ).joinToString(" · ").ifEmpty { null }
        }
        showResult(
            session.id,
            AppNotification(
                kind = AppNotificationKind.SOURCE_MIGRATION_COMPLETE,
                title = title,
                body = body,
                onClick = NotificationResponse.Open(HomeDestination.SourceMigrationReview(session.id)),
            ),
        )
    }

    fun withdraw(sessionId: SourceMigrationSessionId) {
        poster.withdraw(progressKey(sessionId))
        poster.withdraw(resultKey(sessionId))
    }

    private fun progress(
        sessionId: SourceMigrationSessionId,
        title: StringResource,
        text: String,
        progress: NotificationProgress,
        pause: suspend () -> Unit,
    ) = AppNotification(
        kind = AppNotificationKind.SOURCE_MIGRATION_PROGRESS,
        title = context.stringResource(title),
        body = text,
        progress = progress,
        urgency = NotificationUrgency.Low,
        onClick = NotificationResponse.Open(HomeDestination.SourceMigrationReview(sessionId)),
        actions = listOf(
            NotificationAction(context.stringResource(MR.strings.action_pause), NotificationResponse.Run(pause)),
        ),
    )

    private fun showProgress(sessionId: SourceMigrationSessionId, notification: AppNotification) {
        if (visibility.isShown(sessionId)) {
            withdraw(sessionId)
            return
        }
        poster.post(progressKey(sessionId), notification)
    }

    private fun showResult(sessionId: SourceMigrationSessionId, notification: AppNotification) {
        withdraw(sessionId)
        if (visibility.isShown(sessionId)) return
        poster.post(resultKey(sessionId), notification)
    }

    companion object {
        /** The key the session's progress posts under, which Android's workers also run in the foreground under. */
        fun progressKey(
            sessionId: SourceMigrationSessionId,
        ) = NotificationKey("source-migration-progress", sessionId.value)

        private fun resultKey(sessionId: SourceMigrationSessionId) =
            NotificationKey("source-migration-result", sessionId.value)
    }
}
