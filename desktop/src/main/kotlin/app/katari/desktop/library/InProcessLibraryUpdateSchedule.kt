package app.katari.desktop.library

import app.katari.core.metro.AppCoroutineScope
import app.katari.desktop.work.ExistingWorkPolicy
import app.katari.desktop.work.InProcessWork
import app.katari.desktop.work.InProcessWorkRequest
import app.katari.desktop.work.ResumableWork
import app.katari.library.update.planning.LibraryUpdateSchedulePeriod
import app.katari.profiles.core.ProfileDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.library.service.LibraryUpdateQueue
import tachiyomi.domain.library.service.LibraryUpdateSchedule
import tachiyomi.domain.library.service.LibraryUpdateSchedule.Companion.unlockCheckWorkName
import tachiyomi.domain.library.service.LibraryUpdateSchedule.Companion.workName
import tachiyomi.domain.work.WorkOutcome
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/**
 * Each profile's automatic library updates as a periodic [InProcessWork] schedule, which runs while the app is open and
 * runs once at launch when the app was closed while one was due (D019). A due schedule queues the profile's update
 * once online. Desktop can't tell charging or Wi-Fi apart, so it offers no device restrictions.
 *
 * An unlock check waits only while the app is open: the next launch schedules it again from the library.
 */
@Inject
@SingleIn(AppScope::class)
class InProcessLibraryUpdateSchedule(
    private val work: InProcessWork,
    private val period: LibraryUpdateSchedulePeriod,
    private val profileDatabase: ProfileDatabase,
    private val activeProfileProvider: ActiveProfileProvider,
    private val queue: LibraryUpdateQueue,
    @AppCoroutineScope private val scope: CoroutineScope,
) : LibraryUpdateSchedule, ResumableWork {
    override val offersDeviceRestrictions: Boolean = false

    override val kinds: Set<String> = setOf(KIND, UNLOCK_CHECK_KIND)

    private val unlockCheckWaits = mutableMapOf<Long, UnlockCheckWait>()

    override suspend fun schedule(profileId: Long, prefInterval: Int?) {
        val interval = period.hours(profileId, prefInterval)
        if (interval == null) {
            cancel(profileId)
            return
        }
        work.schedulePeriodic(
            workName(profileId),
            interval.hours,
            InProcessWorkRequest(
                resumeAs = KIND,
                input = mapOf(KEY_PROFILE to profileId.toString()),
                requiresNetwork = true,
            ) {
                queue.startAutomatic(profileId)
                WorkOutcome.Done
            },
        )
    }

    override suspend fun scheduleUnlockCheck(profileId: Long, unlockAt: Long?) {
        synchronized(unlockCheckWaits) {
            val now = Clock.System.now().toEpochMilliseconds()
            // A wait whose time has come is queueing its check, which cancelling would lose.
            unlockCheckWaits.remove(profileId)?.takeIf { it.unlockAt > now }?.job?.cancel()
            if (unlockAt == null) return
            val job = scope.launch {
                delay((unlockAt - now).coerceAtLeast(0L).milliseconds)
                queueUnlockCheck(profileId)
            }
            unlockCheckWaits[profileId] = UnlockCheckWait(unlockAt, job)
        }
    }

    /** Has the unlock check of [profileId] run once online; one already waiting for that checks what this one would. */
    private fun queueUnlockCheck(profileId: Long) {
        work.enqueue(
            unlockCheckWorkName(profileId),
            ExistingWorkPolicy.Keep,
            InProcessWorkRequest(
                resumeAs = UNLOCK_CHECK_KIND,
                input = mapOf(KEY_PROFILE to profileId.toString()),
                requiresNetwork = true,
            ) {
                queue.startUnlockCheck(profileId)
                WorkOutcome.Done
            },
        )
    }

    override suspend fun scheduleActiveProfile(prefInterval: Int?) {
        schedule(activeProfileProvider.activeProfileId, prefInterval)
    }

    override suspend fun scheduleAll() {
        profileDatabase.getProfiles(includeArchived = true).forEach { profile ->
            schedule(profile.id)
        }
    }

    override fun cancel(profileId: Long) {
        work.cancelPeriodic(workName(profileId))
    }

    override fun nextRunFlow(profileId: Long): Flow<Long?> = work.nextRunAt(workName(profileId))

    override suspend fun resume(kind: String, input: Map<String, String>) {
        val profileId = input[KEY_PROFILE]?.toLongOrNull() ?: return
        if (kind == UNLOCK_CHECK_KIND) queueUnlockCheck(profileId) else schedule(profileId)
    }

    private class UnlockCheckWait(val unlockAt: Long, val job: Job)

    private companion object {
        const val KIND = "LibraryUpdate-auto"
        const val UNLOCK_CHECK_KIND = "LibraryUpdate-unlock"
        const val KEY_PROFILE = "profile"
    }
}
