package app.katari.entry.interactions.child

import kotlinx.coroutines.flow.Flow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.MergedReading

interface EntryChildListInteraction {
    fun sortedForReading(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter>

    fun sortedForDisplay(
        entry: Entry,
        chapters: List<EntryChapter>,
        memberIds: List<Long>,
        reading: MergedReading,
    ): List<EntryChapter>
}

interface EntryChildProgressInteraction {
    fun progressLabels(request: EntryChildProgressRequest): Flow<Map<Long, EntryChildProgressLabel>>
}

fun interface EntryMissingChildGapInteraction {
    fun buildDisplayList(request: EntryChildListRequest): EntryChildListDisplay
}

interface EntryScanlatorFilterInteraction {
    fun scanlatorsFor(entry: Entry, chapter: EntryChapter): List<String>
    fun normalizeScanlator(entry: Entry, scanlator: String): String?
}
