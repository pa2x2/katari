package app.katari.upcoming

import app.katari.domain.upcoming.UpcomingRelease
import kotlinx.datetime.LocalDate
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason

sealed interface UpcomingUIModel {
    val key: String

    data class Header(val date: LocalDate, val entryCount: Int) : UpcomingUIModel {
        override val key: String get() = "upcoming-header-$date"
    }

    /** @param notCheckedReason why the next automatic update would leave the title out, for reasons that last. */
    data class Item(
        val release: UpcomingRelease,
        val notCheckedReason: EntryUpdateDecisionReason? = null,
    ) : UpcomingUIModel {
        override val key: String get() = "upcoming-${release.item.entry.id}"
    }
}
