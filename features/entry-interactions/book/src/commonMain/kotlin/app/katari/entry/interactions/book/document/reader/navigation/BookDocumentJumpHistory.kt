package app.katari.entry.interactions.book.document.reader.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.katari.entry.interactions.book.document.model.BookDocumentPosition
import app.katari.entry.interactions.book.document.model.locatorAt
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerLocation
import tachiyomi.domain.entry.model.EntryChapter

/** One session-scoped return point, captured before the most recent explicit jump and retained through reflow. */
internal class BookDocumentJumpHistory {
    /** Where the reader was last seen. */
    var location: BookDocumentViewerLocation<EntryChapter>? = null
        private set
    var returnTarget by mutableStateOf<BookDocumentNavigationTarget?>(null)
        private set

    fun observe(location: BookDocumentViewerLocation<EntryChapter>) {
        this.location = location
    }

    fun rememberOrigin() {
        val location = location ?: return
        remember(location)
    }

    /** A jump to the position already on screen moves nowhere, so it leaves no return point. */
    fun rememberOrigin(destinationSectionKey: String, destination: BookDocumentPosition) {
        val location = location ?: return
        if (location.section.key == destinationSectionKey && location.position == destination) return
        remember(location)
    }

    private fun remember(location: BookDocumentViewerLocation<EntryChapter>) {
        returnTarget = BookDocumentNavigationTarget(
            chapter = location.section.owner,
            locator = location.section.document.document.locatorAt(location.position),
            restorePosition = true,
        )
    }

    fun dismiss() {
        returnTarget = null
    }
}
