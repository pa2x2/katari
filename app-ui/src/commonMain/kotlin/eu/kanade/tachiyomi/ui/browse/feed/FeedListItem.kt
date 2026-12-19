package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Immutable
import eu.kanade.domain.source.model.FeedItemRef
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.source.model.CatalogListItem

/** An item a feed shows: its entry, and for a release, the release's chapters as stored here, newest first. */
@Immutable
data class FeedListItem(
    val ref: FeedItemRef,
    val entry: CatalogListItem,
    val chapters: List<EntryChapter> = emptyList(),
)
