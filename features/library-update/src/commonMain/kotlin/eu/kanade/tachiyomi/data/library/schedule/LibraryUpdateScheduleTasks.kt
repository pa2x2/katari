package eu.kanade.tachiyomi.data.library.schedule

import app.katari.core.work.BackgroundRun
import app.katari.core.work.BackgroundTask
import app.katari.core.work.WorkOutcome
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.StringKey
import tachiyomi.domain.library.service.LibraryUpdateQueue

/** Queues a profile's automatic update. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(AutomaticLibraryUpdateTask.KIND)
class AutomaticLibraryUpdateTask(private val queue: LibraryUpdateQueue) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val profileId = run.input[KEY_PROFILE]?.toLongOrNull() ?: return WorkOutcome.Failed
        queue.startAutomatic(profileId)
        return WorkOutcome.Done
    }

    companion object {
        const val KIND = "LibraryUpdate-auto"

        fun inputOf(profileId: Long): Map<String, String> = mapOf(KEY_PROFILE to profileId.toString())
    }
}

/** Checks the series whose locked chapters were due to open. */
@Inject
@ContributesIntoMap(AppScope::class)
@StringKey(LibraryUnlockCheckTask.KIND)
class LibraryUnlockCheckTask(private val queue: LibraryUpdateQueue) : BackgroundTask {
    override suspend fun run(run: BackgroundRun): WorkOutcome {
        val profileId = profileIdOf(run.input) ?: return WorkOutcome.Failed
        return queue.startUnlockCheck(profileId)
    }

    companion object {
        const val KIND = "LibraryUpdate-unlock"

        private const val KEY_CHECK_AT = "check_at"

        fun inputOf(profileId: Long, checkAt: Long): Map<String, String> =
            mapOf(KEY_PROFILE to profileId.toString(), KEY_CHECK_AT to checkAt.toString())

        internal fun profileIdOf(input: Map<String, String>): Long? = input[KEY_PROFILE]?.toLongOrNull()

        internal fun checkAtOf(input: Map<String, String>): Long? = input[KEY_CHECK_AT]?.toLongOrNull()
    }
}

private const val KEY_PROFILE = "profile"
