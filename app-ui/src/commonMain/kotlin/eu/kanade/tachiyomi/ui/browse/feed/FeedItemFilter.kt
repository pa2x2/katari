package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.tachiyomi.source.entry.EntryContentRating
import tachiyomi.domain.entry.model.Entry

/**
 * What a feed leaves out: entries in the library when [hideInLibraryItems], and entries rated above
 * [highestContentRating].
 */
data class FeedItemFilter(
    val hideInLibraryItems: Boolean,
    val highestContentRating: EntryContentRating,
) {
    val leavesOutAny: Boolean
        get() = hideInLibraryItems || highestContentRating < EntryContentRating.ADULTS

    fun shows(entry: Entry): Boolean =
        !(hideInLibraryItems && entry.favorite) && entry.isRatedWithin(highestContentRating)
}
