package app.katari.entry.interactions.state

import app.katari.entry.interactions.download.EntryDownloadLifecycleEvent
import app.katari.entry.interactions.download.EntryDownloadLifecycleEventSink
import app.katari.entry.interactions.history.EntryHistoryFeature
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.withAllVersionsOf

internal class DefaultEntryConsumptionFeature(
    private val applicableTypes: Set<EntryType>,
    private val interaction: EntryConsumptionInteraction,
    private val downloadLifecycle: EntryDownloadLifecycleEventSink,
    private val history: EntryHistoryFeature,
    private val chapters: EntryChapterRepository,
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

        if (consumed) {
            chapters.noteMarkedRead(changed.map(EntryChapter::id))
            history.recordManualCompletions(entry, changed)
            val _ = downloadLifecycle.onEvent(EntryDownloadLifecycleEvent.MarkedConsumed(entry, changed))
        }
        return EntryConsumptionResult.Changed(changed)
    }

    /** In a versions merge, marking a chapter marks every title's copy of it. */
    private suspend fun withOtherVersions(entry: Entry, children: List<EntryChapter>): List<EntryChapter> {
        val merged = getEntryWithChapters.awaitMerged(entry)
        if (merged.kind != MergeKind.VERSIONS) return children
        return merged.chapters.withAllVersionsOf(children, entry)
    }
}
