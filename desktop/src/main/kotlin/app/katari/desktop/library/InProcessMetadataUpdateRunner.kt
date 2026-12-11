package app.katari.desktop.library

import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.data.library.LibraryMetadataUpdater
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.library.service.MetadataUpdateRunner
import tachiyomi.domain.library.service.MetadataUpdateRunner.Companion.WORK_NAME

/** Refreshes the active profile's library details as [InProcessWork], one refresh at a time. */
@Inject
@SingleIn(AppScope::class)
class InProcessMetadataUpdateRunner(
    private val work: InProcessWork,
    private val activeProfileProvider: ActiveProfileProvider,
    // One per refresh, as each keeps its own progress.
    private val updater: () -> LibraryMetadataUpdater,
) : MetadataUpdateRunner, ResumableWork {
    override val kinds: Set<String> = setOf(WORK_NAME)

    override suspend fun startNow(): Boolean {
        if (work.currentWorks(WORK_NAME).any { it.isRunning }) return false
        start(activeProfileProvider.activeProfileId)
        return true
    }

    override suspend fun stop() {
        work.currentWorks(WORK_NAME).filter { it.isRunning }.forEach { work.cancelById(it.id) }
    }

    override suspend fun resume(kind: String, input: Map<String, String>) {
        input[KEY_PROFILE]?.toLongOrNull()?.let(::start)
    }

    private fun start(profileId: Long) {
        work.enqueue(
            WORK_NAME,
            ExistingWorkPolicy.Keep,
            InProcessWorkRequest(resumeAs = WORK_NAME, input = mapOf(KEY_PROFILE to profileId.toString())) {
                updater().update(profileId)
            },
        )
    }

    private companion object {
        const val KEY_PROFILE = "profile"
    }
}
