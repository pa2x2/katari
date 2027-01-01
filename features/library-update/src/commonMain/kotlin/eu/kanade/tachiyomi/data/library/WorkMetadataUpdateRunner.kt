package eu.kanade.tachiyomi.data.library

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkOutcome
import app.katari.core.work.isRunning
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.library.service.MetadataUpdateRunner
import tachiyomi.domain.library.service.MetadataUpdateRunner.Companion.WORK_NAME

/** Refreshes the active profile's library details as [BackgroundWork], one refresh at a time. */
@Inject
@ContributesBinding(AppScope::class)
class WorkMetadataUpdateRunner(
    private val work: BackgroundWork,
    private val activeProfileProvider: ActiveProfileProvider,
) : MetadataUpdateRunner {
    override suspend fun startNow(): Boolean {
        if (work.isRunning(WORK_NAME)) return false
        val request = BackgroundWorkRequest(
            kind = WORK_NAME,
            input = MetadataUpdateTask.inputOf(activeProfileProvider.activeProfileId),
        )
        work.enqueue(WORK_NAME, ExistingWorkPolicy.Keep, request)
        return true
    }

    override suspend fun stop() = work.cancel(WORK_NAME)
}

/** Runs [LibraryMetadataUpdater] for the profile that was active when the refresh started. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(MetadataUpdateRunner.WORK_NAME)
class MetadataUpdateTask(private val updater: LibraryMetadataUpdater) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val profileId = profileIdOf(run.input) ?: return WorkOutcome.Failed
        run.goForeground()
        return updater.update(profileId)
    }

    companion object {
        private const val KEY_PROFILE = "profile"

        fun inputOf(profileId: Long): Map<String, String> = mapOf(KEY_PROFILE to profileId.toString())

        /** The profile the refresh with [input] runs for. */
        fun profileIdOf(input: Map<String, String>): Long? = input[KEY_PROFILE]?.toLongOrNull()
    }
}
