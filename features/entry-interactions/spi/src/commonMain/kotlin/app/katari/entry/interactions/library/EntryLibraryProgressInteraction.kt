package app.katari.entry.interactions.library

import app.katari.entry.interactions.runtime.requireProcessor
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryProgressState

interface EntryLibraryProgressInteraction {
    fun evidence(entry: Entry, progressStates: List<EntryProgressState>): EntryLibraryProgressEvidence
}

internal class ProviderBackedEntryLibraryProgressInteraction(
    private val providers: Map<EntryType, EntryLibraryProgressProvider>,
) : EntryLibraryProgressInteraction {
    override fun evidence(
        entry: Entry,
        progressStates: List<EntryProgressState>,
    ): EntryLibraryProgressEvidence {
        val provider = providers.requireProcessor("library progress", entry.type)
        return provider.evidence(entry, progressStates)
    }
}
