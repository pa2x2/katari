package eu.kanade.tachiyomi.ui.reader.progress

/** What showing a page means for its chapter's progress. */
internal enum class PageReading {
    /** The chapter was turned back into from the one after it, and its saved place hasn't been reached. */
    LOOKED_BACK,

    /** Where reading goes on from. */
    PLACE,

    /** The chapter's last page, not reached by reading: the chapter is finished only by turning past it. */
    PLACE_AT_END,

    /** The chapter's last page, reached by reading up to it. */
    END,
}

/**
 * Tells reading a chapter from looking into it, as the reader moves from page to page. Turning back out of a chapter
 * lands on the last page of the one before, and the page slider can go to any page, so being on a last page doesn't
 * by itself mean the chapter was read.
 */
internal class ChapterReadingTracker {
    private var chapterId: Long? = null
    private var lastShown = -1
    private var reading = PageReading.PLACE

    /**
     * Follows the reader to the pages from [first] to [last] of [chapterId], two while a spread shows, and says what
     * that means. [endPage] is the chapter's last page and [savedPage] its saved place, 0 for none; all are page
     * indexes. [turnedBackInto] says the reader came from a later chapter by turning pages, and [jumped] that the
     * controls moved it here.
     */
    fun onPagesShown(
        chapterId: Long?,
        first: Int,
        last: Int,
        endPage: Int,
        savedPage: Int,
        turnedBackInto: Boolean,
        jumped: Boolean,
    ): PageReading {
        val sameChapter = chapterId == this.chapterId
        // The same page again, as when pages are grouped anew, is no progress
        if (sameChapter && last == lastShown) return reading

        val lookedBack = if (sameChapter) reading == PageReading.LOOKED_BACK && !jumped else turnedBackInto
        // A place saved on the last page was jumped to, as reading up to it finishes the chapter
        val readUpToHere = when {
            sameChapter -> !lookedBack && !jumped && last > lastShown
            else -> first == 0 || (first <= savedPage && savedPage < endPage)
        }
        reading = when {
            lookedBack && (last == endPage || first > savedPage) -> PageReading.LOOKED_BACK
            last < endPage -> PageReading.PLACE
            readUpToHere -> PageReading.END
            else -> PageReading.PLACE_AT_END
        }
        this.chapterId = chapterId
        lastShown = last
        return reading
    }
}
