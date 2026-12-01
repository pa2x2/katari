package app.katari.entry.interactions.book.library

import app.katari.entry.interactions.book.runtime.requireBook
import app.katari.entry.interactions.library.EntryLibraryProgressEvidence
import app.katari.entry.interactions.library.EntryLibraryProgressProvider
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryProgressState

internal object BookLibraryProgressProvider : EntryLibraryProgressProvider {

    override fun evidence(entry: Entry, progressStates: List<EntryProgressState>): EntryLibraryProgressEvidence {
        entry.requireBook()
        val states = progressStates
            .filter { it.chapterId != null }
        val inProgress = states
            .filter { !it.completed && !it.locator.isEmpty }
            .maxByOrNull { it.locatorUpdatedAt }

        return EntryLibraryProgressEvidence(
            hasMediaProgress = states.any { !it.locator.isEmpty },
            inProgressItemId = inProgress?.chapterId,
            inProgressFraction = inProgress?.locator?.let { locator ->
                (locator.progression ?: locator.totalProgression)?.toFloat()
            },
            lastActivityAt = states.maxOfOrNull { it.locatorUpdatedAt } ?: 0L,
        )
    }
}
