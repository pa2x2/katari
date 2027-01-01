package eu.kanade.tachiyomi.ui.library

import androidx.compose.runtime.Immutable
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.category.model.Category
import tachiyomi.domain.library.model.LibraryGroupingDimension
import tachiyomi.domain.library.model.LibraryItemKey
import tachiyomi.domain.library.model.LibrarySort
import tachiyomi.i18n.text.joinToLine

@Immutable
data class LibraryPage(
    val id: String,
    val primaryTab: LibraryPageTab,
    val secondaryTab: LibraryPageTab? = null,
    val tertiaryTab: LibraryPageTab? = null,
    val category: Category? = null,
    val sourceId: Long? = null,
    val entryType: EntryType? = null,
    val itemIds: List<LibraryItemKey> = emptyList(),
    /** Null until the page is sorted. */
    val order: LibraryPageOrder? = null,
)

/**
 * The order a page's entries are in: its sort, and the drawn seed when that sort is [LibrarySort.Type.Random]. Another
 * value means the order was replaced, not that entries joined, left or moved within it.
 */
@Immutable
data class LibraryPageOrder(
    val type: LibrarySort.Type,
    val direction: LibrarySort.Direction,
    val randomSeed: Int?,
)

@Immutable
data class LibraryPageTab(
    val id: String,
    val title: String,
    val category: Category? = null,
    val dimension: LibraryGroupingDimension? = null,
    val itemCount: Int? = null,
)

fun LibraryPage.displayTitle(defaultCategoryTitle: String): String {
    val primaryTitle = primaryTab.displayTitle(defaultCategoryTitle)
    val secondaryTitle = secondaryTab?.displayTitle(defaultCategoryTitle)
    val tertiaryTitle = tertiaryTab?.displayTitle(defaultCategoryTitle)
    return listOfNotNull(primaryTitle, secondaryTitle, tertiaryTitle).joinToLine(" / ")
}

fun LibraryPageTab.displayTitle(defaultCategoryTitle: String): String {
    return if (category?.isSystemCategory == true) {
        defaultCategoryTitle
    } else {
        title
    }
}
