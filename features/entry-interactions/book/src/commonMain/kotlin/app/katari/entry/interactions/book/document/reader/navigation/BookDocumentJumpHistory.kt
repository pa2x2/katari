package app.katari.entry.interactions.book.document.reader.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.katari.entry.interactions.book.document.model.BookDocumentPosition
import app.katari.entry.interactions.book.document.model.locatorAt
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerLocation
import tachiyomi.domain.entry.model.EntryChapter

/**
 * One session-scoped return point, retained through reflow: the place before the most recent explicit jump or search,
 * and after going back to it the place that was left, so returning goes to and fro.
 */
internal class BookDocumentJumpHistory {
    /** Where the reader was last seen. */
    var location: BookDocumentViewerLocation<EntryChapter>? = null
        private set
    var returnTarget by mutableStateOf<BookDocumentNavigationTarget?>(null)
        private set

    /**
     * Whether the system's back goes to [returnTarget] before it leaves the book. Only a jump sets it, and reading on
     * from where the jump led ends it.
     */
    var backReturns by mutableStateOf(false)
        private set

    /** The place a return under way leaves. */
    private var departure: BookDocumentNavigationTarget? = null

    fun observe(location: BookDocumentViewerLocation<EntryChapter>) {
        this.location = location
    }

    fun rememberOrigin() {
        val location = location ?: return
        remember(location.asTarget(), backReturns = true)
    }

    /** A jump to the position already on screen moves nowhere, so it leaves no return point. */
    fun rememberOrigin(destinationSectionKey: String, destination: BookDocumentPosition) {
        val location = location ?: return
        if (location.section.key == destinationSectionKey && location.position == destination) return
        remember(location.asTarget(), backReturns = true)
    }

    /** Offers the way back to [origin] without back taking it, unless the reader is still there. */
    fun offerReturn(origin: BookDocumentViewerLocation<EntryChapter>) {
        val location = location
        if (location?.section?.key == origin.section.key && location.position == origin.position) return
        remember(origin.asTarget(), backReturns = false)
    }

    /** Starts going back, and returns where to. */
    fun beginReturn(): BookDocumentNavigationTarget? {
        departure = location?.asTarget()
        return returnTarget
    }

    /** The reader is back at the return point, which gives way to the place it left. */
    fun completeReturn() {
        remember(departure?.takeUnless { it == returnTarget }, backReturns = false)
    }

    fun readOn() {
        backReturns = false
    }

    fun dismiss() = remember(null, backReturns = false)

    private fun remember(target: BookDocumentNavigationTarget?, backReturns: Boolean) {
        returnTarget = target
        this.backReturns = backReturns
        departure = null
    }

    private fun BookDocumentViewerLocation<EntryChapter>.asTarget() = BookDocumentNavigationTarget(
        chapter = section.owner,
        locator = section.document.document.locatorAt(position),
        restorePosition = true,
    )
}
