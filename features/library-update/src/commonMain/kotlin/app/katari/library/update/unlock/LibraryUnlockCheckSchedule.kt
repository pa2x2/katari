package app.katari.library.update.unlock

import app.katari.core.metro.AppCoroutineScope
import app.katari.core.metro.StartupWarmup
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.model.ScheduledUnlock
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.library.service.LibraryUpdateSchedule
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Keeps each profile's unlock check at the next time a series of its library is due one for a chapter scheduled at its
 * source, as the library changes, its series are refreshed and those times pass. A time that passed while the app was
 * closed is checked for at launch.
 */
@Inject
@ContributesIntoSet(AppScope::class)
class LibraryUnlockCheckSchedule(
    private val chapterRepository: EntryChapterRepository,
    private val schedule: LibraryUpdateSchedule,
    @AppCoroutineScope private val scope: CoroutineScope,
) : StartupWarmup {
    override fun warmUp() {
        scope.launch { follow() }
    }

    private suspend fun follow() {
        // What this process scheduled, by profile, so an unchanged time isn't scheduled again on every change.
        val scheduled = mutableMapOf<Long, Set<Long>>()
        chapterRepository.subscribeLibraryScheduledUnlocks()
            .map { unlocks ->
                unlocks.groupBy(ScheduledUnlock::profileId)
                    .mapValues { (_, own) -> own.mapTo(mutableSetOf(), ScheduledUnlock::checkAt) }
            }
            .distinctUntilChanged()
            .collectLatest { checkTimes ->
                while (true) {
                    val now = Clock.System.now().toEpochMilliseconds()
                    val soonest = (scheduled.keys + checkTimes.keys).mapNotNull { profileId ->
                        val (past, ahead) = checkTimes[profileId].orEmpty().partition { it <= now }
                        // One check covers every series due by then
                        val due = past.maxOrNull()
                        val next = ahead.minOrNull()
                        val known = scheduled[profileId].orEmpty()
                        val times = setOfNotNull(due, next)
                        if (times != known) {
                            if (due != null && due !in known) schedule.scheduleUnlockCheck(profileId, due)
                            schedule.scheduleUnlockCheck(profileId, next)
                            if (times.isEmpty()) scheduled.remove(profileId) else scheduled[profileId] = times
                        }
                        next
                    }.minOrNull() ?: break
                    delay((soonest - now).milliseconds)
                }
            }
    }
}
