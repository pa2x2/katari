package app.katari.entry.interactions.manga.navigation

import app.katari.entry.interactions.manga.runtime.requireManga
import app.katari.entry.interactions.manga.state.lastReadAt
import app.katari.entry.interactions.manga.state.pageIndex
import app.katari.entry.interactions.navigation.EntryContinueProcessor
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.chapterToContinue

internal object MangaContinueProcessor : EntryContinueProcessor {
    override fun findNext(
        entry: Entry,
        chapters: List<EntryChapter>,
        progressStates: List<EntryProgressState>,
        mergeKind: MergeKind,
    ): EntryChapter? {
        entry.requireManga()
        return chapters.chapterToContinue(
            entry = entry,
            reading = MergedReading.fromProgress(mergeKind, entry, chapters, progressStates),
            begun = progressStates
                .filter { !it.completed && it.pageIndex > 0L }
                .sortedByDescending { it.lastReadAt }
                .mapNotNull(EntryProgressState::chapterId),
        )
    }
}
