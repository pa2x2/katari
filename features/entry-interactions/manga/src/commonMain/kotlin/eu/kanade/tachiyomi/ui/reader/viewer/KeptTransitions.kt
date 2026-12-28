package eu.kanade.tachiyomi.ui.reader.viewer

import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.ShownEntryChildTransitions
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter

/** Whether [transition] keeps its slot once the chapter it leads to has loaded, [shown] being those seen so far. */
internal fun ChapterTransitionMode.keepsTransition(
    transition: EntryChildTransition<ReaderChapter>,
    shown: ShownEntryChildTransitions<ReaderChapter>,
): Boolean = when (this) {
    ChapterTransitionMode.ALWAYS -> true
    ChapterTransitionMode.WHEN_NEEDED -> transition in shown
    // Hidden mode drops the slot as soon as the destination chapter is loaded, so the slot the reader is parked on
    // turns into pages instead of waiting for another swipe or scroll
    ChapterTransitionMode.HIDDEN -> false
}
