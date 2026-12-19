package eu.kanade.tachiyomi.ui.browse.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner

/**
 * Holds the [FeedViewModel] of the timeline the Feeds screen shows, and only that one. A feed's timeline is cleared when
 * its preset changes, so a model left behind for an earlier key would show that cleared copy if its key came back, as
 * when filters are changed and then changed back.
 */
internal class ShownFeedTimelineStore : ViewModel(), ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()

    private var shownKey: String? = null

    /** The store for the timeline [key] names, after clearing the one shown before it. */
    fun forTimeline(key: String): ViewModelStoreOwner {
        if (key != shownKey) {
            viewModelStore.clear()
            shownKey = key
        }
        return this
    }

    override fun onCleared() {
        viewModelStore.clear()
    }
}
