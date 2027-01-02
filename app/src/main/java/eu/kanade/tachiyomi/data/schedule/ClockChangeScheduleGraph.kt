package eu.kanade.tachiyomi.data.schedule

import eu.kanade.tachiyomi.ui.stats.recap.delivery.StatisticsRecapSchedule
import tachiyomi.domain.backup.service.BackupCreateSchedule
import tachiyomi.domain.library.service.LibraryUpdateSchedule

/** Graph entry points of the clock change receiver, which Android constructs. */
interface ClockChangeScheduleGraph {
    val backupCreateSchedule: BackupCreateSchedule
    val libraryUpdateSchedule: LibraryUpdateSchedule
    val statisticsRecapSchedule: StatisticsRecapSchedule
}
