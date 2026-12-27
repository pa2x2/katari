package app.katari.android.sync

import app.katari.sync.client.localsource.send.LocalSendingProgress
import app.katari.sync.client.status.SyncStatusFlow
import app.katari.sync.client.trigger.SyncBackgroundRun
import app.katari.sync.ui.notice.SyncNotifications

/** Graph entry points of the sync job, which WorkManager constructs. */
interface SyncWorkGraph {
    val syncBackgroundRun: SyncBackgroundRun
    val syncStatusFlow: SyncStatusFlow
    val localSendingProgress: LocalSendingProgress
    val syncNotifications: SyncNotifications
}
