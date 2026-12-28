package app.katari.upcoming

import app.katari.domain.upcoming.UpcomingRelease
import kotlinx.datetime.LocalDate
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason

/** The titles expected on [date]. */
data class UpcomingDay(val date: LocalDate, val titles: List<UpcomingTitle>)

data class UpcomingTitle(
    val release: UpcomingRelease,
    /** Why the next automatic update would leave the title out, for reasons that last. */
    val notCheckedReason: EntryUpdateDecisionReason?,
)
