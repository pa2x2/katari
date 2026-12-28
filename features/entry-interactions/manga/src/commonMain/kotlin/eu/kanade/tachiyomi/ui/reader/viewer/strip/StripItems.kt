package eu.kanade.tachiyomi.ui.reader.viewer.strip

import app.katari.entry.interactions.viewer.EntryChildTransition
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderViewerItem
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.model.addPages
import eu.kanade.tachiyomi.ui.reader.viewer.calculateChapterGap

/**
 * What the long strip shows, top to bottom: the current chapter's pages with the loaded pages of the chapters on either
 * side, and the transitions between them. [keepsTransition] says which transitions to loaded neighbours stay; they show
 * anyway when chapters are missing between or the neighbour hasn't loaded. A [singleTitle] starts at its first page, as
 * it never has a chapter before that to tell of.
 */
internal fun stripItems(
    chapters: ViewerChapters,
    keepsTransition: (EntryChildTransition<ReaderChapter>) -> Boolean,
    singleTitle: Boolean,
): List<ReaderViewerItem> = buildList {
    val prevHasMissingChapters = calculateChapterGap(chapters.current, chapters.previous) > 0
    val nextHasMissingChapters = calculateChapterGap(chapters.next, chapters.current) > 0

    addPages(chapters.previous?.pages)
    val previousTransition = chapters.previousTransition()
    if (
        !singleTitle &&
        (
            prevHasMissingChapters ||
                chapters.previous?.state !is ReaderChapter.State.Loaded ||
                keepsTransition(previousTransition)
            )
    ) {
        add(ReaderViewerItem.Transition(previousTransition))
    }
    addPages(chapters.current.pages)
    val nextTransition = chapters.nextTransition()
    if (
        nextHasMissingChapters ||
        chapters.next?.state !is ReaderChapter.State.Loaded ||
        keepsTransition(nextTransition)
    ) {
        add(ReaderViewerItem.Transition(nextTransition))
    }
    addPages(chapters.next?.pages)
}
