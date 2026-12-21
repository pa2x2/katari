package app.katari.entry.interactions.book.library

import app.katari.entry.interactions.book.runtime.requireBook
import app.katari.entry.interactions.library.EntryLibraryProgressEvidence
import app.katari.entry.interactions.library.EntryLibraryProgressProvider
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapterProgressSummary

internal object BookLibraryProgressProvider : EntryLibraryProgressProvider {

    override fun evidence(entry: Entry, progress: EntryChapterProgressSummary): EntryLibraryProgressEvidence {
        entry.requireBook()
        val inProgress = progress.unfinished
            .filter { !it.locator.isEmpty }
            .maxByOrNull { it.locatorUpdatedAt }

        return EntryLibraryProgressEvidence(
            hasMediaProgress = progress.totals.any { it.anyLocator },
            inProgressItemId = inProgress?.chapterId,
            inProgressFraction = inProgress?.locator?.let { locator ->
                (locator.progression ?: locator.totalProgression)?.toFloat()
            },
            lastActivityAt = progress.totals.maxOfOrNull { it.lastLocatorUpdatedAt } ?: 0L,
        )
    }
}
