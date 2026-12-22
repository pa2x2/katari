package eu.kanade.presentation.history

import tachiyomi.domain.entry.model.EntryCover
import tachiyomi.domain.history.model.HistoryItem

/**
 * UI item for the unified History list. Holds the domain [HistoryItem] plus the resolved
 * visible entry metadata (merged target id/title/cover).
 */
data class HistoryUiItem(
    val historyItem: HistoryItem,
    val visibleEntryId: Long,
    val visibleTitle: String,
    /** The merged member's own title; null unless it differs from [visibleTitle]. */
    val memberTitle: String?,
    val visibleCoverData: EntryCover,
    /** The language the chapter is in, while its series shows several. */
    val chapterLanguage: String? = null,
)
