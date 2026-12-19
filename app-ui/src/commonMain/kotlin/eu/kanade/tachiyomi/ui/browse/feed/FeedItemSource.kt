package eu.kanade.tachiyomi.ui.browse.feed

import eu.kanade.domain.source.model.FeedItemRef
import kotlinx.coroutines.flow.Flow

/**
 * The items a feed shows, as its timeline names them. [FeedViewModel] starts loading while it is constructed, so it
 * is handed a finished source instead of calling into a subclass whose own properties are not assigned yet.
 */
interface FeedItemSource<T : Any> {
    suspend fun observeItems(refs: List<FeedItemRef>): Flow<List<T>>

    fun itemRef(item: T): FeedItemRef

    fun isItemInLibrary(item: T): Boolean

    suspend fun filterNonLibraryRefs(refs: List<FeedItemRef>): List<FeedItemRef>
}
