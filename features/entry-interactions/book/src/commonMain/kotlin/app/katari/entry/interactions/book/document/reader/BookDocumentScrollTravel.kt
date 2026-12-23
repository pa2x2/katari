package app.katari.entry.interactions.book.document.reader

import androidx.compose.foundation.lazy.LazyListLayoutInfo
import kotlin.math.abs

/**
 * How far the scrolling viewport has moved from where the reader last landed. It follows the items themselves, so a
 * wheel, a key and a finger count alike and scrolling back takes away what scrolling on added.
 */
internal class BookDocumentScrollTravel {
    private var offsets: Map<Any, Int> = emptyMap()
    private var travelled = 0

    fun landed(layout: LazyListLayoutInfo) {
        travelled = 0
        offsets = layout.offsets()
    }

    /** Takes the next [layout] and says whether the viewport is now a whole screen or more from the landing. */
    fun leftScreen(layout: LazyListLayoutInfo): Boolean {
        val screen = layout.viewportEndOffset - layout.viewportStartOffset
        val next = layout.offsets()
        val kept = next.keys.firstOrNull(offsets::containsKey)
        if (kept != null) {
            travelled += offsets.getValue(kept) - next.getValue(kept)
        } else if (offsets.isNotEmpty() && next.isNotEmpty()) {
            // Nothing of the last layout is left on screen, as when a key goes to the end of the chapter
            travelled = screen
        }
        offsets = next
        return screen > 0 && abs(travelled) >= screen
    }

    private fun LazyListLayoutInfo.offsets() = visibleItemsInfo.associate { it.key to it.offset }
}
