package app.katari.entry.interactions.anime.navigation

import app.katari.entry.interactions.anime.runtime.requireAnime
import app.katari.entry.interactions.anime.state.positionMs
import app.katari.entry.interactions.navigation.EntryContinueProcessor
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.firstToContinue

internal object AnimeContinueProcessor : EntryContinueProcessor {
    override fun findNext(
        entry: Entry,
        chapters: List<EntryChapter>,
        progressStates: List<EntryProgressState>,
        mergeKind: MergeKind,
    ): EntryChapter? {
        entry.requireAnime()
        if (chapters.isEmpty()) return null

        val chapterIds = chapters.map { it.id }.toSet()
        val states = progressStates
            .filter { it.chapterId in chapterIds }
        val stateByChapterId = states.associateBy { it.chapterId }

        // Only the episode watched last: once that one is finished, the next is wanted, not another left halfway before.
        // Watched episodes can be missing from chapters, which may hold only what Continue can land on.
        return progressStates.filter { it.positionMs > 0L && (it.completed || it.chapterId in chapterIds) }
            .maxByOrNull { it.locatorUpdatedAt }
            ?.takeUnless { it.completed }
            ?.let { watching -> chapters.first { it.id == watching.chapterId } }
            ?: chapters.firstToContinue(
                entry,
                MergedReading.fromProgress(mergeKind, entry, chapters, states),
            ) { chapter ->
                chapter.read || stateByChapterId[chapter.id]?.completed == true
            }
    }
}
