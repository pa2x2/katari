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
import kotlinx.coroutines.launch
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.library.service.LibraryUpdateSchedule
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Keeps each profile's unlock check at the next time a chapter of its library scheduled at its source opens, as the
 * library's chapters change and as those times pass, so that series is checked once its chapter opens.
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
        val scheduled = mutableMapOf<Long, Long>()
        chapterRepository.subscribeLibraryUnlockTimes()
            .distinctUntilChanged()
            .collectLatest { unlockTimes ->
                while (true) {
                    val now = Clock.System.now().toEpochMilliseconds()
                    val next = unlockTimes.mapValues { (_, times) -> times.filter { it > now }.minOrNull() }
                    (scheduled.keys + next.keys).forEach { profileId ->
                        val unlockAt = next[profileId]
                        if (scheduled[profileId] == unlockAt) return@forEach
                        schedule.scheduleUnlockCheck(profileId, unlockAt)
                        if (unlockAt == null) scheduled.remove(profileId) else scheduled[profileId] = unlockAt
                    }
                    val soonest = scheduled.values.minOrNull() ?: break
                    delay((soonest - now).milliseconds)
                }
            }
    }
}
