package app.katari.entry.interactions.book.navigation

import app.katari.entry.interactions.book.runtime.requireBook
import app.katari.entry.interactions.viewer.EntryChildWindow
import app.katari.entry.interactions.viewer.entryChildWindow
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.ReadableChapter
import tachiyomi.domain.entry.service.readingPastLocks
import tachiyomi.domain.entry.service.sortedForReading
import kotlin.time.Clock

internal class BookChapterNavigationResolver(
    private val getEntryWithChapters: GetEntryWithChapters,
) {
    suspend fun resolve(entry: Entry, current: EntryChapter): EntryChildWindow<EntryChapter>? {
        return resolveAll(
            entry,
            current.id,
        ).map(ReadableChapter::chapter).entryChildWindow(current.id, EntryChapter::id)
    }

    /**
     * [entry]'s chapters in reading order without those of excluded scanlators or locked at their source, as the manga
     * reader reads them. The chapter [currentChapterId] stays, so one opened directly, such as from a notification,
     * still opens.
     */
    suspend fun resolveAll(entry: Entry, currentChapterId: Long): List<ReadableChapter> {
        entry.requireBook()
        val merged = getEntryWithChapters.awaitMerged(entry, applyScanlatorFilter = true)
        val shown = merged.chapters
        val chapters = if (shown.any { it.id == currentChapterId }) {
            shown
        } else {
            shown + getEntryWithChapters.awaitChapters(entry).filter { it.id == currentChapterId }
        }
        val reading = chapters.find { it.id == currentChapterId }
            ?.let { merged.viewing(entry, it) }
            ?: MergedReading(merged.kind, readingMemberId = null)
        return chapters.sortedForReading(entry, reading)
            .readingPastLocks(Clock.System.now().toEpochMilliseconds()) { it.id == currentChapterId }
    }
}
