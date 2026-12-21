package app.katari.entry.interactions.manga.library

import app.katari.entry.interactions.library.EntryLibraryProgressEvidence
import app.katari.entry.interactions.library.EntryLibraryProgressProvider
import app.katari.entry.interactions.manga.runtime.requireManga
import app.katari.entry.interactions.manga.state.lastReadAt
import app.katari.entry.interactions.manga.state.maxPageIndex
import app.katari.entry.interactions.manga.state.pageIndex
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapterProgressSummary

internal object MangaLibraryProgressProvider : EntryLibraryProgressProvider {

    override fun evidence(entry: Entry, progress: EntryChapterProgressSummary): EntryLibraryProgressEvidence {
        entry.requireManga()
        val inProgress = progress.unfinished
            .filter { it.pageIndex > 0L }
            .maxByOrNull { it.lastReadAt }

        return EntryLibraryProgressEvidence(
            hasMediaProgress = progress.totals.any { it.maxPageIndex > 0L },
            inProgressItemId = inProgress?.chapterId,
            inProgressFraction = inProgress?.locator?.progression?.toFloat(),
            lastActivityAt = progress.totals.maxOfOrNull { it.lastReadAt } ?: 0L,
        )
    }
}
