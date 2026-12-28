package app.katari.entry.interactions.book.document.reader.transition

import app.katari.entry.interactions.book.document.reader.BookDocumentChapterLoadState
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.viewer.EntryChildTransition
import tachiyomi.domain.entry.model.EntryChapter

/**
 * True when when-needed mode drops the boundary for seamless reading: a populated boundary whose
 * destination document is already prepared, contiguous and not failed. Terminal boundaries,
 * unprepared or failed destinations and chapter gaps keep the full card so the reader still
 * explains what happened and settling on the row can request the destination. A card that
 * [wasShown] stays, rather than vanish in front of the reader once its destination is prepared.
 *
 * Mirrors the manga adapters, which omit the transition slot once the neighbor chapter is loaded
 * and contiguous.
 */
internal fun isSeamlessWhenNeededBoundary(
    displayMode: ChapterTransitionMode,
    transition: EntryChildTransition<EntryChapter>,
    isDestinationPrepared: Boolean,
    destinationLoadState: BookDocumentChapterLoadState?,
    wasShown: Boolean,
): Boolean {
    if (displayMode != ChapterTransitionMode.WHEN_NEEDED) return false
    if (wasShown) return false
    if (transition.to == null) return false
    if (!isDestinationPrepared) return false
    if (destinationLoadState is BookDocumentChapterLoadState.Failed) return false
    return boundaryChapterGap(transition) <= 0
}
