package app.katari.entry.interactions.anime.library

import app.katari.entry.interactions.anime.runtime.requireAnime
import app.katari.entry.interactions.anime.state.durationMs
import app.katari.entry.interactions.anime.state.lastWatchedAt
import app.katari.entry.interactions.anime.state.maxPositionMs
import app.katari.entry.interactions.anime.state.positionMs
import app.katari.entry.interactions.library.EntryLibraryProgressEvidence
import app.katari.entry.interactions.library.EntryLibraryProgressProvider
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapterProgressSummary

internal object AnimeLibraryProgressProvider : EntryLibraryProgressProvider {

    override fun evidence(entry: Entry, progress: EntryChapterProgressSummary): EntryLibraryProgressEvidence {
        entry.requireAnime()
        val inProgress = progress.unfinished
            .filter { it.positionMs > 0L && it.durationMs > 0L }
            .maxByOrNull { it.lastWatchedAt }

        return EntryLibraryProgressEvidence(
            hasMediaProgress = progress.totals.any { it.maxPositionMs > 0L },
            inProgressItemId = inProgress?.chapterId,
            inProgressFraction = inProgress?.let {
                (it.positionMs.toFloat() / it.durationMs.toFloat()).coerceIn(0f, 1f)
            },
            lastActivityAt = progress.totals.maxOfOrNull { it.lastWatchedAt } ?: 0L,
        )
    }
}
