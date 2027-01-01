package app.katari.sync.ui.work

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.WorkOutcome
import app.katari.sync.client.trigger.SyncBackgroundRun
import app.katari.sync.client.trigger.SyncBackgroundWork
import app.katari.sync.ui.notice.SyncNotifications
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey

/** A long run of sync, which can take many minutes, so it shows its progress. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(SyncBackgroundWork.LONG_RUN_WORK_NAME)
class SyncLongRunTask(
    private val sync: SyncBackgroundRun,
    private val notifications: SyncNotifications,
) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        run.goForeground()
        return try {
            sync.longRun(notifications::showLongRun)
        } finally {
            notifications.withdrawLongRun()
        }
    }
}

/** Waits until the files of local titles are sent, showing how far that got. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(SyncBackgroundWork.LOCAL_TITLES_WORK_NAME)
class SyncLocalTitlesTask(
    private val sync: SyncBackgroundRun,
    private val notifications: SyncNotifications,
) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        run.goForeground()
        return try {
            sync.sendLocalTitles(notifications::showLocalTitles)
        } finally {
            notifications.withdrawLocalTitles()
        }
    }
}
