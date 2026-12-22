package eu.kanade.tachiyomi.ui.reader.loader

import androidx.annotation.CallSuper
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage

/**
 * A loader used to load pages into the reader. Any open resources must be cleaned up when the
 * method [recycle] is called.
 */
internal abstract class PageLoader {

    /**
     * Whether this loader has been already recycled.
     */
    var isRecycled = false
        private set

    abstract var isLocal: Boolean

    /**
     * Returns the list of pages of a chapter.
     */
    abstract suspend fun getPages(): List<ReaderPage>

    /**
     * Loads the page. May also preload other pages.
     * Progress of the page loading should be followed via [page.statusFlow].
     * [loadPage] is not currently guaranteed to complete, so it should be launched asynchronously.
     */
    open suspend fun loadPage(page: ReaderPage) {}

    /** Loads a page with a surface-specific number of following pages to enqueue. */
    open suspend fun loadPage(page: ReaderPage, preloadCount: Int) {
        loadPage(page)
    }

    /**
     * Marks [page] as the page currently being read.
     *
     * Page bindings may ask the loader to prepare off-screen pages. This signal is reserved for
     * the page selected by the reading surface, so loaders can prioritize user-visible work.
     */
    open fun selectPage(page: ReaderPage) {}

    /**
     * Starts background preparation for [page] without attaching a viewer observer.
     */
    open fun preloadPage(page: ReaderPage) {}

    /** Starts background preparation for exactly the supplied pages. */
    open fun preloadPages(pages: List<ReaderPage>) {
        pages.forEach(::preloadPage)
    }

    /** Replaces the current surface-owned preload window. */
    open fun setPreloadPages(pages: List<ReaderPage>) {
        preloadPages(pages)
    }

    /**
     * Moves the reading position to [page], so a loader that downloads pages loads the rest of the chapter around
     * it. Without [wholeChapter] only the pages right around [page] load ahead.
     */
    open fun readAhead(page: ReaderPage, wholeChapter: Boolean) {}

    /** Stops loading ahead once the reading position has moved to another chapter. */
    open fun stopReadingAhead() {}

    /**
     * Retries the given [page] in case it failed to load. This method only makes sense when an
     * online source is used.
     */
    open fun retryPage(page: ReaderPage) {}

    /**
     * The URI of the music track [page] plays under, as a file on the device that the player opens, fetched or
     * unpacked first if it must be; null for a page without music or a loader whose chapters have none.
     */
    open suspend fun musicUri(page: ReaderPage): String? = null

    /**
     * Recycles this loader. Implementations must override this method to clean up any active
     * resources.
     */
    @CallSuper
    open fun recycle() {
        isRecycled = true
    }
}
