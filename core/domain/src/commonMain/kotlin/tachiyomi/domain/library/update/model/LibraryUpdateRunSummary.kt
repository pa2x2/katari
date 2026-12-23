package tachiyomi.domain.library.update.model

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository

/** The latest library update in numbers, for the places that link to its report. */
data class LibraryUpdateRunSummary(val run: LibraryUpdateRun, val counts: LibraryUpdateOutcomeCounts) {
    val isRunning: Boolean
        get() = run.finishedAt == null
}

fun LibraryUpdateReportRepository.subscribeLatestSummary(): Flow<LibraryUpdateRunSummary?> {
    return subscribeLatestRun().flatMapLatest { run ->
        if (run == null) {
            flowOf(null)
        } else {
            subscribeLatestRunStatuses().map { statuses ->
                LibraryUpdateRunSummary(
                    run,
                    LibraryUpdateOutcomeCounts.of(statuses.filter { it.decidedAt >= run.startedAt }),
                )
            }
        }
    }
}
