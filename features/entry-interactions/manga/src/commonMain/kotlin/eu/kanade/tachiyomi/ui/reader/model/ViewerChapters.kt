package eu.kanade.tachiyomi.ui.reader.model

import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.EntryChildWindow
import app.katari.entry.interactions.viewer.entryChildTransitionItemAtAnchor

internal typealias ViewerChapters = EntryChildWindow<ReaderChapter>

internal sealed interface ReaderViewerItem {
    /**
     * [page], with [facing] beside it while the pager shows two pages at once: the page after [page] in reading order,
     * from the same chapter.
     */
    data class Page(val page: ReaderPage, val facing: ReaderPage? = null) : ReaderViewerItem {
        fun shows(other: ReaderPage): Boolean = page == other || facing == other
    }

    data class Transition(
        val transition: EntryChildTransition<ReaderChapter>,
    ) : ReaderViewerItem
}

internal fun ReaderViewerItem?.automaticTransitionLoadDestination(): ReaderChapter? =
    (this as? ReaderViewerItem.Transition)
        ?.transition
        ?.to
        ?.takeIf { it.state == ReaderChapter.State.Wait }

/**
 * The page to show when these chapters leave out [shownBefore], the slot shown until now: past a transition out of the
 * current chapter that gave way to its loaded neighbour, that neighbour's nearest page, and else the page the current
 * chapter opens at. Null while that chapter has no pages.
 */
internal fun ViewerChapters.pageInPlaceOf(shownBefore: ReaderViewerItem?): ReaderPage? {
    val transition = (shownBefore as? ReaderViewerItem.Transition)?.transition?.takeIf { it.from == current }
    val beyond = when (transition?.direction) {
        EntryChildDirection.PREVIOUS -> transition.to?.pages?.lastOrNull()
        EntryChildDirection.NEXT -> transition.to?.pages?.firstOrNull()
        null -> null
    }
    return beyond ?: current.pages?.let { it[minOf(current.requestedPage, it.lastIndex)] }
}

internal fun automaticTransitionLoadItemAtAnchor(
    centeredItem: ReaderViewerItem?,
    firstVisibleItem: ReaderViewerItem?,
    lastVisibleItem: ReaderViewerItem?,
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
): ReaderViewerItem.Transition? {
    return entryChildTransitionItemAtAnchor(
        centeredItem = centeredItem,
        firstVisibleItem = firstVisibleItem,
        lastVisibleItem = lastVisibleItem,
        canScrollBackward = canScrollBackward,
        canScrollForward = canScrollForward,
        transitionOf = { (it as? ReaderViewerItem.Transition)?.transition },
        isActionable = { item, _ -> item.automaticTransitionLoadDestination() != null },
    ) as? ReaderViewerItem.Transition
}

internal fun MutableList<ReaderViewerItem>.addPages(pages: List<ReaderPage>?) {
    pages?.forEach { page ->
        add(ReaderViewerItem.Page(page))
    }
}

internal fun ViewerChapters.ref() {
    current.ref()
    previous?.ref()
    next?.ref()
}

internal fun ViewerChapters.unref() {
    current.unref()
    previous?.unref()
    next?.unref()
}
