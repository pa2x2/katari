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
     * Whether the last pages shown moved reading on: not when the reader opened at the chapter's saved place, or
     * showed the same pages anew. Saved then, the place would pass for the newest reading and win over reading done
     * on another device since.
     */
    var readingMoved = false
        private set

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
        if (sameChapter && last == lastShown) {
            readingMoved = false
            return reading
        }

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
        // A chapter turned into with nothing saved starts at its first page, and that is reading on
        val openedAtSavedPlace = !sameChapter && savedPage in first..last && (this.chapterId == null || savedPage > 0)
        readingMoved = !openedAtSavedPlace
        this.chapterId = chapterId
        lastShown = last
        return reading
    }
}
