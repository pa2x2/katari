package app.katari.android.work

import app.katari.core.work.workmanager.RetiredWork
import app.katari.core.work.workmanager.RetiredWorker
import app.katari.core.work.workmanager.RetiredWorkers
import app.katari.entry.interactions.chapterwork.EntryChapterWorkNotificationPresenter
import app.katari.entry.interactions.download.EntryDownloadWorkController
import app.katari.sourcemigration.work.SourceMigrationWork
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapSchedule
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.entry.service.ChapterListWalkScheduler

/**
 * The workers earlier versions queued work under, by the class names they were released with. The ones each content type
 * had for its downloads are left out: every type's queue starts the shared download work itself as it is restored.
 */
@BindingContainer
object RetiredWorkBindings {
    @Provides
    fun retiredWorkers(activeProfileProvider: ActiveProfileProvider): RetiredWorkers {
        val sync = RetiredSyncJob
        val chapterWork = workOf(EntryChapterWorkNotificationPresenter.WORK_NAME)
        val migrationDiscovery = workOf(SourceMigrationWork.DISCOVERY_WORK_NAME)
        val migrationExecution = workOf(SourceMigrationWork.EXECUTION_WORK_NAME)
        val downloads = workOf(EntryDownloadWorkController.WORK_NAME)
        return RetiredWorkers(
            mapOf(
                "mihon.app.sync.SyncJob" to sync,
                "app.katari.android.sync.SyncJob" to sync,
                "mihon.feature.migration.work.SourceMigrationDiscoveryWorker" to migrationDiscovery,
                "app.katari.sourcemigration.work.SourceMigrationDiscoveryWorker" to migrationDiscovery,
                "mihon.feature.migration.work.SourceMigrationExecutionWorker" to migrationExecution,
                "app.katari.sourcemigration.work.SourceMigrationExecutionWorker" to migrationExecution,
                "mihon.entry.interactions.translate.work.EntryTranslateJob" to chapterWork,
                "app.katari.entry.interactions.translate.work.EntryTranslateJob" to chapterWork,
                "app.katari.entry.interactions.chapterwork.work.EntryChapterWorkJob" to chapterWork,
                "mihon.entry.interactions.download.EntryDownloadJob" to downloads,
                "app.katari.entry.interactions.download.EntryDownloadJob" to downloads,
                "eu.kanade.tachiyomi.data.backup.create.BackupCreateJob" to RetiredBackupCreateJob,
                "eu.kanade.tachiyomi.data.backup.create.BackupDeliveryJob" to
                    workOf(BackupCreateSchedule.DELIVERY_WORK_NAME),
                "eu.kanade.tachiyomi.data.backup.restore.BackupRestoreJob" to RetiredBackupRestoreJob,
                "eu.kanade.tachiyomi.data.chapterlist.ChapterListWalkJob" to
                    workOf(ChapterListWalkScheduler.WORK_NAME),
                "eu.kanade.tachiyomi.data.library.LibraryUpdateJob" to
                    RetiredLibraryUpdateJob(activeProfileProvider),
                "eu.kanade.tachiyomi.data.library.LibraryAutoUpdateTrigger" to RetiredLibraryAutoUpdateTrigger,
                "eu.kanade.tachiyomi.data.library.MetadataUpdateJob" to
                    RetiredMetadataUpdateJob(activeProfileProvider),
                "eu.kanade.tachiyomi.data.statistics.StatisticsRecapNotificationJob" to
                    workOf(StatisticsRecapSchedule.WORK_NAME),
            ),
        )
    }

    /** A worker whose input, if it had any, reads as that of [kind]. */
    private fun workOf(kind: String) = RetiredWorker { data, _ -> RetiredWork(kind, data.asText()) }
}
