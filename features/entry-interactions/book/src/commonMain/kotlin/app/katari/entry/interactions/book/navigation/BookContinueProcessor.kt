package app.katari.entry.interactions.book.navigation

import app.katari.entry.interactions.book.runtime.requireBook
import app.katari.entry.interactions.navigation.EntryContinueProcessor
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.chapterToContinue

internal object BookContinueProcessor : EntryContinueProcessor {
    override fun findNext(
        entry: Entry,
        chapters: List<EntryChapter>,
        progressStates: List<EntryProgressState>,
        mergeKind: MergeKind,
    ): EntryChapter? {
        entry.requireBook()
        return chapters.chapterToContinue(
            entry = entry,
            reading = MergedReading.fromProgress(mergeKind, entry, chapters, progressStates),
            begun = progressStates
                .filter { !it.completed && !it.locator.isEmpty }
                .sortedByDescending { it.locatorUpdatedAt }
                .mapNotNull(EntryProgressState::chapterId),
        )
    }
}
