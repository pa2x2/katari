package eu.kanade.tachiyomi.ui.library

import androidx.compose.runtime.Immutable
import app.katari.entry.interactions.library.EntryLibraryFilterAvailability
import app.katari.entry.interactions.library.EntryLibraryFilterControlAvailability
import app.katari.entry.interactions.library.EntryLibraryFilterKind
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.library.model.LibraryItem

/**
 * The filters over the library and what they hide.
 *
 * @param downloadedOnly the app-wide switch, which stands in for the Downloaded filter and which the library's own
 * filters can't turn off.
 * @param hidden the entries the filters leave out, of those the search matches.
 */
@Immutable
data class LibraryFiltering(
    val filters: Map<EntryLibraryFilterKind, TriState> = emptyMap(),
    val downloadedOnly: Boolean = false,
    val availability: EntryLibraryFilterAvailability = EntryLibraryFilterAvailability(
        progressSummary = EntryLibraryFilterControlAvailability(emptySet(), emptySet()),
        bookmarking = EntryLibraryFilterControlAvailability(emptySet(), emptySet()),
        outsideReleasePeriod = EntryLibraryFilterControlAvailability(emptySet(), emptySet()),
    ),
    val hidden: List<LibraryItem> = emptyList(),
) {
    val isActive: Boolean
        get() = filters.isNotEmpty()

    /** What the filters hide of the category page [page], or of the whole library on any other. */
    fun hiddenFrom(page: LibraryPage?): List<LibraryItem> {
        val categoryId = page?.category?.id ?: return hidden
        return hidden.filter { categoryId in it.categories }
    }

    /** Whether clearing the library's own filters would bring back none of [hidden]. */
    fun isDownloadedOnlyHiding(hidden: List<LibraryItem>): Boolean =
        downloadedOnly && hidden.none(LibraryItem::isDownloadedOrLocal)
}

internal val LibraryItem.isDownloadedOrLocal: Boolean
    get() = isLocal || downloadCount > 0
