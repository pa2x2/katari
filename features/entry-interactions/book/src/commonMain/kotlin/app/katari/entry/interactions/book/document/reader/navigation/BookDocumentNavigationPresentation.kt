package app.katari.entry.interactions.book.document.reader.navigation

import app.katari.entry.interactions.book.document.model.resolvePosition
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderState
import app.katari.entry.interactions.book.publication.BookLocator
import app.katari.entry.interactions.book.publication.BookNavigationItem
import app.katari.entry.interactions.reader.navigation.EntryReaderNavigationRow
import tachiyomi.domain.entry.model.EntryChapter

internal data class BookDocumentNavigationTarget(
    val chapter: EntryChapter,
    val locator: BookLocator? = null,
    val restorePosition: Boolean = false,
    val returnToOrigin: Boolean = false,
)

internal data class BookDocumentNavigationPresentation(
    val rows: List<EntryReaderNavigationRow<BookDocumentNavigationTarget>>,
    val selectedIndex: Int,
)

/** Whether there is something to list: a series' chapters, or the parts of a title that is always one chapter. */
internal val BookDocumentReaderState.hasContents: Boolean
    get() = !singleTitle || publicationNavigation.values.any { it.withoutRedundantChapterStart().isNotEmpty() }

/**
 * Source chapters remain reachable regardless of the shape or size of their internal contents. A title that is always
 * one chapter lists only that chapter's contents, as the chapter itself is the whole title.
 */
internal fun BookDocumentReaderState.documentNavigationPresentation(): BookDocumentNavigationPresentation {
    val rows = navigationPresentation.chapters.flatMap { chapter ->
        val contents = publicationNavigation[chapter.id].orEmpty().withoutRedundantChapterStart()
        if (singleTitle) {
            contents.navigationRows(chapter, 0)
        } else {
            listOf(navigationPresentation.chapterRow(chapter, BookDocumentNavigationTarget(chapter))) +
                contents.navigationRows(chapter, 1)
        }
    }
    val sections = loadedSections[currentChapterId]?.sections.orEmpty()
    fun progression(locator: BookLocator, saved: Boolean = false): Float? {
        val section = sections.firstOrNull { it.document.document.resourceId == locator.resourceId } ?: return null
        val document = section.document.document
        val position =
            (if (saved) document.resolvePosition(locator) else document.navigationPosition(locator)) ?: return null
        return section.totalProgression(document.progressionAt(position))
    }
    val currentProgress = navigationLocator?.let { progression(it, saved = true) }
    val selected = if (currentProgress == null) {
        null
    } else {
        rows.withIndex()
            .filter { it.value.item.chapter.id == currentChapterId }
            .mapNotNull { row ->
                row.value.item.locator?.let { progression(it) }?.takeIf { it <= currentProgress }
                    ?.let { row.index to it }
            }
            .maxWithOrNull(compareBy<Pair<Int, Float>> { it.second }.thenBy { it.first })?.first
    }
    return BookDocumentNavigationPresentation(
        rows,
        selected ?: rows.indexOfFirst { it.item.chapter.id == currentChapterId },
    )
}

private fun List<BookNavigationItem>.navigationRows(
    chapter: EntryChapter,
    depth: Int,
): List<EntryReaderNavigationRow<BookDocumentNavigationTarget>> = flatMap { item ->
    listOf(
        EntryReaderNavigationRow(
            item = BookDocumentNavigationTarget(chapter, item.target),
            title = item.title.orEmpty(),
            depth = depth,
        ),
    ) + item.children.navigationRows(chapter, depth + 1)
}

/**
 * A single top-level item targeting its resource start duplicates its chapter row.
 *
 * Single-resource prose publications expose one such item (chapter title at progression 0).
 * The chapter row already navigates to the beginning, so rendering both produces the
 * visited-chapter nested duplicates. Meaningful internal navigation either has children
 * or targets a fragment/non-zero position and is retained.
 */
private fun List<BookNavigationItem>.withoutRedundantChapterStart(): List<BookNavigationItem> {
    if (size != 1) return this
    val single = single()
    if (single.children.isNotEmpty()) return this
    val target = single.target
    if (target.fragments.isNotEmpty()) return this
    if (target.logicalPosition != null) return this
    if (target.progression != null && target.progression != 0.0) return this
    if (target.totalProgression != null && target.totalProgression != 0.0) return this
    if (target.textContext != null) return this
    if (target.extensions.isNotEmpty()) return this
    return emptyList()
}
