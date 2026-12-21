package app.katari.entry.interactions.child

import app.katari.entry.interactions.runtime.EntryChildListProcessor
import app.katari.entry.interactions.runtime.EntryChildProgressProcessor
import app.katari.entry.interactions.runtime.EntryMissingChildGapProcessor
import app.katari.entry.interactions.runtime.EntryScanlatorFilterProcessor
import app.katari.entry.interactions.runtime.requireProcessor
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergedReading

internal class ProviderBackedEntryChildListInteraction(
    private val processors: Map<EntryType, EntryChildListProcessor>,
) : EntryChildListInteraction {
    override fun sortedForReading(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter> {
        val processor = processors.requireProcessor("child list", entry.type)
        return processor.sortedForReading(entry, chapters, memberIds, reading)
    }

    override fun sortedForDisplay(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter> {
        val processor = processors.requireProcessor("child list", entry.type)
        return processor.sortedForDisplay(entry, chapters, memberIds, reading)
    }
}

internal class ProviderBackedEntryChildProgressInteraction(
    private val processors: Map<EntryType, EntryChildProgressProcessor>,
) : EntryChildProgressInteraction {
    override fun progressLabels(request: EntryChildProgressRequest): Flow<Map<Long, EntryChildProgressLabel>> {
        val processor = processors.requireProcessor("child progress", request.entry.type)
        return processor.progressLabels(request)
    }
}

internal class ProviderBackedEntryMissingChildGapInteraction(
    private val processors: Map<EntryType, EntryMissingChildGapProcessor>,
) : EntryMissingChildGapInteraction {
    override fun buildDisplayList(request: EntryChildListRequest): EntryChildListDisplay {
        val processor = processors.requireProcessor("missing child gaps", request.entry.type)
        return processor.buildDisplayList(request)
    }
}

internal class ProviderBackedEntryScanlatorFilterInteraction(
    private val processors: Map<EntryType, EntryScanlatorFilterProcessor>,
) : EntryScanlatorFilterInteraction {
    override fun scanlatorsFor(entry: Entry, chapter: EntryChapter): List<String> {
        val processor = processors.requireProcessor("scanlator filter", entry.type)
        return processor.scanlatorsFor(entry, chapter)
    }

    override fun normalizeScanlator(entry: Entry, scanlator: String): String? {
        val processor = processors.requireProcessor("scanlator filter", entry.type)
        return processor.normalizeScanlator(entry, scanlator)
    }
}
