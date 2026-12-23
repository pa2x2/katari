package app.katari.entry.interactions.book.document.reader.search

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.katari.entry.interactions.book.document.reader.BookDocumentViewerLocation
import tachiyomi.domain.entry.model.EntryChapter

/**
 * Search in the chapter being read. While [query] is set, the chapter's [matches] are marked and one of them is
 * current, which the reader shows. A new query starts from the first match after where reading was when the search
 * opened; closing stays at the match and says where that was, so the reader can offer the way back.
 */
@Stable
internal class BookDocumentChapterSearch {
    /** Null while the search is closed. */
    var query by mutableStateOf<String?>(null)
        private set
    var matches by mutableStateOf<List<BookDocumentSearchMatch>>(emptyList())
        private set

    /** -1 while no match is current, such as after reading on into another chapter. */
    var currentIndex by mutableIntStateOf(-1)
        private set

    private var origin: BookDocumentViewerLocation<EntryChapter>? = null

    /** Whether a match was shown, so there is somewhere to go back from. */
    private var moved = false
    private var foundQuery: String? = null
    private var foundChapterId: Long? = null
    private var pendingResult: BookDocumentBookSearchResult? = null

    val current: BookDocumentSearchMatch? get() = matches.getOrNull(currentIndex)

    // Derived once per change, so text on the page sees the same marks until they really change.
    val marks: BookDocumentSearchMarks? by derivedStateOf {
        if (query.isNullOrBlank()) {
            null
        } else {
            BookDocumentSearchMarks(
                matches.groupBy(BookDocumentSearchMatch::sectionKey) { it.match },
                current,
            )
        }
    }

    fun open(location: BookDocumentViewerLocation<EntryChapter>?) {
        query = ""
        origin = location
    }

    fun changeQuery(value: String) {
        query = value
    }

    /**
     * Takes the open chapter's matches for [forQuery] and returns the one to show: the first after where reading was
     * for a new query, or a whole-book result the reader picked. A chapter read into with the same query shows none.
     */
    fun found(
        forQuery: String,
        chapterId: Long,
        sectionKeys: List<String>,
        chapterMatches: List<BookDocumentSearchMatch>,
    ): BookDocumentSearchMatch? {
        if (forQuery != query) return null
        matches = chapterMatches
        foundChapterId = chapterId
        val picked = pendingResult
        val index = when {
            picked != null -> chapterMatches.indexOfFirst(picked::locates).also { if (it >= 0) pendingResult = null }
            forQuery != foundQuery -> {
                val originSection = sectionKeys.indexOf(origin?.section?.key)
                val originOffset = origin?.let { it.section.document.document.logicalOffset(it.position) } ?: 0
                chapterMatches.indexOfFirst {
                    val section = sectionKeys.indexOf(it.sectionKey)
                    section > originSection || (section == originSection && it.match.start >= originOffset)
                }.takeIf { it >= 0 } ?: if (chapterMatches.isEmpty()) -1 else 0
            }
            else -> -1
        }
        foundQuery = forQuery
        currentIndex = index
        return current?.also { moved = true }
    }

    /** Steps to the next match, or the previous one when [forward] is false, wrapping around the chapter. */
    fun step(forward: Boolean): BookDocumentSearchMatch? {
        if (matches.isEmpty()) return null
        currentIndex = when {
            currentIndex < 0 -> if (forward) 0 else matches.lastIndex
            forward -> (currentIndex + 1) % matches.size
            else -> (currentIndex - 1 + matches.size) % matches.size
        }
        moved = true
        return current
    }

    /**
     * Makes a whole-book [result] current: straight away when it is in the open chapter, and otherwise once its
     * chapter opens and its matches come in, so null means there is nothing to show yet.
     */
    fun showResult(result: BookDocumentBookSearchResult): BookDocumentSearchMatch? {
        moved = true
        if (result.chapter.id == foundChapterId) {
            val index = matches.indexOfFirst(result::locates)
            if (index >= 0) {
                currentIndex = index
                return current
            }
        }
        pendingResult = result
        return null
    }

    /** Closes the search and returns where it opened, if it moved the reader. */
    fun close(): BookDocumentViewerLocation<EntryChapter>? {
        val target = origin?.takeIf { moved }
        moved = false
        query = null
        matches = emptyList()
        currentIndex = -1
        origin = null
        foundQuery = null
        foundChapterId = null
        pendingResult = null
        return target
    }
}
