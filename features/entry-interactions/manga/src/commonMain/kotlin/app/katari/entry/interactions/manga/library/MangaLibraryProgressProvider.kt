package app.katari.entry.interactions.manga.library

import app.katari.entry.interactions.library.EntryLibraryProgressEvidence
import app.katari.entry.interactions.library.EntryLibraryProgressProvider
import app.katari.entry.interactions.manga.runtime.requireManga
import app.katari.entry.interactions.manga.state.lastReadAt
import app.katari.entry.interactions.manga.state.pageIndex
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryProgressState

internal object MangaLibraryProgressProvider : EntryLibraryProgressProvider {

    override fun evidence(entry: Entry, progressStates: List<EntryProgressState>): EntryLibraryProgressEvidence {
        entry.requireManga()
        val progress = progressStates
            .filter { it.chapterId != null }
        val inProgress = progress
            .filter { !it.completed && it.pageIndex > 0L }
            .maxByOrNull { it.lastReadAt }

        return EntryLibraryProgressEvidence(
            hasMediaProgress = progress.any { it.pageIndex > 0L },
            inProgressItemId = inProgress?.chapterId,
            inProgressFraction = inProgress?.locator?.progression?.toFloat(),
            lastActivityAt = progress.maxOfOrNull { it.lastReadAt } ?: 0L,
        )
    }
}
