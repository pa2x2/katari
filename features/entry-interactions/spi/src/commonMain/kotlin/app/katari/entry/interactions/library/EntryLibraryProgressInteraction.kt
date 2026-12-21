package app.katari.entry.interactions.library

import app.katari.entry.interactions.runtime.requireProcessor
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapterProgressSummary

interface EntryLibraryProgressInteraction {
    fun evidence(entry: Entry, progress: EntryChapterProgressSummary): EntryLibraryProgressEvidence
}

internal class ProviderBackedEntryLibraryProgressInteraction(
    private val providers: Map<EntryType, EntryLibraryProgressProvider>,
) : EntryLibraryProgressInteraction {
    override fun evidence(entry: Entry, progress: EntryChapterProgressSummary): EntryLibraryProgressEvidence {
        val provider = providers.requireProcessor("library progress", entry.type)
        return provider.evidence(entry, progress)
    }
}
