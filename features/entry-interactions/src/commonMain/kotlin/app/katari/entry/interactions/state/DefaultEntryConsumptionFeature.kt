package app.katari.entry.interactions.state

import app.katari.entry.interactions.download.EntryDownloadLifecycleEvent
import app.katari.entry.interactions.download.EntryDownloadLifecycleEventSink
import app.katari.entry.interactions.history.EntryHistoryFeature
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.withAllVersionsOf

internal class DefaultEntryConsumptionFeature(
    private val applicableTypes: Set<EntryType>,
    private val interaction: EntryConsumptionInteraction,
    private val downloadLifecycle: EntryDownloadLifecycleEventSink,
    private val history: EntryHistoryFeature,
    private val chapters: EntryChapterRepository,
    private val progress: EntryProgressRepository,
    private val getEntryWithChapters: GetEntryWithChapters,
) : EntryConsumptionFeature {
    override fun isApplicable(type: EntryType): Boolean = type in applicableTypes

    override fun canSetConsumed(
        type: EntryType,
        status: EntryConsumptionStatus,
        consumed: Boolean,
    ): Boolean {
        if (!isApplicable(type)) return false
        val canChange = shouldChangeConsumption(status, consumed)
        return canChange
    }

    override suspend fun setConsumed(
        entry: Entry,
        children: List<EntryChapter>,
        consumed: Boolean,
    ): EntryConsumptionResult {
        if (!isApplicable(entry.type)) return EntryConsumptionResult.Inapplicable(entry.type)

        val changed = interaction.setConsumed(entry, withOtherVersions(entry, children), consumed)
        if (changed.isEmpty()) return EntryConsumptionResult.NoChange

        if (consumed) finishConsumed(entry, changed)
        return EntryConsumptionResult.Changed(changed)
    }

    override suspend fun mark(
        entry: Entry,
        children: List<EntryChapter>,
        consumed: Boolean,
    ): EntryConsumptionMarking? {
        if (!isApplicable(entry.type)) return null

        val marked = withOtherVersions(entry, children)
        val progressBefore = progress.getByEntryIds(marked.mapTo(mutableSetOf(), EntryChapter::entryId))
        val changed = interaction.setConsumed(entry, marked, consumed)
        if (changed.isEmpty()) return null

        val changedIds = changed.mapTo(mutableSetOf(), EntryChapter::id)
        return DefaultEntryConsumptionMarking(
            children = changed,
            losesPlace = progressBefore.any { it.chapterId in changedIds && interaction.hasPlace(entry, it) },
            consumed = consumed,
            progressBefore = progressBefore.associateBy(EntryProgressState::identity),
            progressAfter = progress.getByChapterIds(changedIds).groupBy(EntryProgressState::chapterId),
            progress = progress,
            chapters = chapters,
            finishConsumed = { finishConsumed(entry, it) },
        )
    }

    private suspend fun finishConsumed(entry: Entry, children: List<EntryChapter>) {
        chapters.noteMarkedRead(children.map(EntryChapter::id))
        history.recordManualCompletions(entry, children)
        val _ = downloadLifecycle.onEvent(EntryDownloadLifecycleEvent.MarkedConsumed(entry, children))
    }

    /** In a versions merge, marking a chapter marks every title's copy of it. */
    private suspend fun withOtherVersions(entry: Entry, children: List<EntryChapter>): List<EntryChapter> {
        val merged = getEntryWithChapters.awaitMerged(entry)
        if (merged.kind != MergeKind.VERSIONS) return children
        return merged.chapters.withAllVersionsOf(children, entry)
    }
}
