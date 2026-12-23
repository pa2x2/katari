package app.katari.library.update.planning

import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.entry.service.nextupdate.FetchInterval
import tachiyomi.domain.library.update.repository.LibraryUpdateReportRepository
import kotlin.time.Instant

data class LibraryUpdatePlanningContext(
    val now: Long,
    /** End of the window in which a predicted release counts as expected now. */
    val fetchWindowUpperBound: Long,
    /** When each entry was last checked by a library update. */
    val lastCheckedAt: Map<Long, Long>,
) {
    /** Reads the context of an update starting at a given time, for screens that show what it would do. */
    class Reader(
        private val reportRepository: LibraryUpdateReportRepository,
        private val fetchInterval: FetchInterval,
    ) {
        suspend fun read(now: Instant): LibraryUpdatePlanningContext = readAll(sequenceOf(now)).single()

        /** The contexts of updates that would start at each of [runs] if none before them checked anything. */
        suspend fun readAll(runs: Sequence<Instant>): Sequence<LibraryUpdatePlanningContext> {
            val timeZone = TimeZoneContext.System.currentTimeZone()
            val lastCheckedAt = reportRepository.getStatuses().values
                .mapNotNull { status -> status.lastCheckedAt?.let { status.entryId to it } }
                .toMap()
            return runs.map { run ->
                LibraryUpdatePlanningContext(
                    now = run.toEpochMilliseconds(),
                    fetchWindowUpperBound = fetchInterval.getWindow(run.toLocalDateTime(timeZone).date, timeZone)
                        .second,
                    lastCheckedAt = lastCheckedAt,
                )
            }
        }
    }
}
