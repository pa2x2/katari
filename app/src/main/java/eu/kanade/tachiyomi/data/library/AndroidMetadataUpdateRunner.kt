package eu.kanade.tachiyomi.data.library

import android.app.Application
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkQuery
import androidx.work.workDataOf
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.util.system.isRunning
import eu.kanade.tachiyomi.util.system.workManager
import kotlinx.coroutines.guava.await
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.library.service.MetadataUpdateRunner
import tachiyomi.domain.library.service.MetadataUpdateRunner.Companion.WORK_NAME

@Inject
class AndroidMetadataUpdateRunner(
    private val application: Application,
    private val activeProfileProvider: ActiveProfileProvider,
) : MetadataUpdateRunner {
    override suspend fun startNow(): Boolean {
        val wm = application.workManager
        if (wm.isRunning(WORK_NAME)) {
            // Already running either as a scheduled or manual job
            return false
        }
        val request = OneTimeWorkRequestBuilder<MetadataUpdateJob>()
            .addTag(WORK_NAME)
            .addTag(WORK_NAME)
            .setInputData(workDataOf(KEY_PROFILE to activeProfileProvider.activeProfileId))
            .build()
        wm.enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)

        return true
    }

    override suspend fun stop() {
        val wm = application.workManager
        val workQuery = WorkQuery.Builder.fromTags(listOf(WORK_NAME))
            .addStates(listOf(WorkInfo.State.RUNNING))
            .build()
        wm.getWorkInfos(workQuery).await()
            // Should only return one work but just in case
            .forEach {
                wm.cancelWorkById(it.id)
            }
    }

    /** The profile the refresh with [inputData] runs for, kept when another profile is opened while it runs. */
    internal fun profileIdOf(inputData: Data): Long {
        return inputData.getLong(KEY_PROFILE, -1L).takeIf { it >= 0L } ?: activeProfileProvider.activeProfileId
    }

    private companion object {
        const val KEY_PROFILE = "profile"
    }
}
