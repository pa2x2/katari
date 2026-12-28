package app.katari.upcoming

import app.katari.domain.upcoming.UpcomingRelease
import kotlinx.datetime.LocalDate
import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason

/** The titles expected on [date], those the next automatic update would leave out last. */
data class UpcomingDay(val date: LocalDate, val titles: List<UpcomingTitle>)

data class UpcomingTitle(
    val release: UpcomingRelease,
    /** Why the next automatic update would leave the title out, for reasons that last. */
    val notCheckedReason: EntryUpdateDecisionReason?,
) {
    val name: String get() = release.item.title

    val cover: EntryCover
        get() = with(release.item) {
            EntryCover(
                entryId = entry.id,
                sourceId = sourceId,
                isFavorite = favorite,
                url = cover,
                lastModified = entry.coverLastModified,
            )
        }
}
