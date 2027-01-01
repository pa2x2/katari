package eu.kanade.tachiyomi.data.library.schedule

import app.katari.core.work.BackgroundWork
import app.katari.core.work.BackgroundWorkRequest
import app.katari.core.work.ExistingWorkPolicy
import app.katari.core.work.WorkBackoff
import app.katari.core.work.WorkNetwork
import app.katari.library.update.planning.LibraryUpdateSchedulePeriod
import app.katari.profiles.core.ProfileDatabase
import app.katari.profiles.core.ProfileStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import tachiyomi.data.ActiveProfileProvider
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_CHARGING
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_NETWORK_NOT_METERED
import tachiyomi.domain.library.service.LibraryPreferences.Companion.DEVICE_ONLY_ON_WIFI
import tachiyomi.domain.library.service.LibraryUpdateSchedule
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

/**
 * Each profile's automatic library updates as a schedule of [BackgroundWork], which queues the profile's update once
 * the device meets the profile's restrictions.
 */
@Inject
@ContributesBinding(AppScope::class)
class WorkLibraryUpdateSchedule(
    private val work: BackgroundWork,
    private val profileDatabase: ProfileDatabase,
    private val profileStore: ProfileStore,
    private val activeProfileProvider: ActiveProfileProvider,
    private val period: LibraryUpdateSchedulePeriod,
) : LibraryUpdateSchedule {
    override val offersDeviceRestrictions: Boolean
        get() = work.offersDeviceConditions

    override suspend fun schedule(profileId: Long, prefInterval: Int?) {
        val interval = period.hours(profileId, prefInterval)
        if (interval == null) {
            cancel(profileId)
            return
        }
        work.schedulePeriodic(
            workName(profileId),
            interval.hours,
            restricted(profileId, AutomaticLibraryUpdateTask.KIND, AutomaticLibraryUpdateTask.inputOf(profileId)),
            flex = 10.minutes,
        )
    }

    override suspend fun scheduleUnlockCheck(profileId: Long, checkAt: Long?) {
        val now = Clock.System.now().toEpochMilliseconds()
        // Only checks still ahead give way: one whose time has come may be starting, and cancelling it would lose it.
        work.currentWorks(LibraryUnlockCheckTask.KIND)
            .filter { LibraryUnlockCheckTask.profileIdOf(it.input) == profileId }
            .mapNotNull { LibraryUnlockCheckTask.checkAtOf(it.input) }
            .filter { it > now && it != checkAt }
            .forEach { work.cancel(unlockCheckWorkName(profileId, it)) }
        if (checkAt == null) return
        val request = restricted(
            profileId,
            LibraryUnlockCheckTask.KIND,
            LibraryUnlockCheckTask.inputOf(profileId, checkAt),
            notBefore = checkAt,
        )
        work.enqueue(unlockCheckWorkName(profileId, checkAt), ExistingWorkPolicy.Keep, request)
    }

    override suspend fun scheduleActiveProfile(prefInterval: Int?) {
        schedule(activeProfileProvider.activeProfileId, prefInterval)
    }

    override suspend fun scheduleAll() {
        work.cancel(LEGACY_WORK_NAME)
        profileDatabase.getProfiles(includeArchived = true).forEach { profile ->
            schedule(profile.id)
        }
    }

    override fun cancel(profileId: Long) = work.cancel(workName(profileId))

    override fun nextRunFlow(profileId: Long): Flow<Long?> = work.nextRunAt(workName(profileId))

    /** Work of [kind] that waits for [profileId]'s device restrictions on automatic updates. */
    private fun restricted(
        profileId: Long,
        kind: String,
        input: Map<String, String>,
        notBefore: Long? = null,
    ): BackgroundWorkRequest {
        val restrictions = LibraryPreferences(profileStore.profileStore(profileId)).autoUpdateDeviceRestrictions.get()
        return BackgroundWorkRequest(
            kind = kind,
            input = input,
            network = WorkNetwork(
                wifi = DEVICE_ONLY_ON_WIFI in restrictions,
                unmetered = DEVICE_NETWORK_NOT_METERED in restrictions,
            ),
            whileCharging = DEVICE_CHARGING in restrictions,
            batteryNotLow = true,
            backoff = BACKOFF,
            notBefore = notBefore,
        )
    }

    // Work queued under these names stays queued across app updates, so they never change
    private companion object {
        /** The single schedule of versions before schedules were kept per profile. */
        const val LEGACY_WORK_NAME = "LibraryUpdate-auto"

        val BACKOFF = WorkBackoff(initialDelay = 10.minutes, exponential = false)

        fun workName(profileId: Long): String = "LibraryUpdate-auto-$profileId"

        fun unlockCheckWorkName(profileId: Long, checkAt: Long): String = "LibraryUpdate-unlock-$profileId-$checkAt"
    }
}
