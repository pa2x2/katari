package app.katari.entry.interactions.lifecycle.profile

import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.child.EntryChildProgressRequest
import app.katari.entry.interactions.child.EntryChildProgressResult
import kotlinx.coroutines.flow.first
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.history.repository.HistoryRepository

/** Reads how far a profile got in its copy of a title, for choosing between two profiles' copies. */
internal class EntryCopyReadings(
    private val chapters: EntryChapterRepository,
    private val history: HistoryRepository,
    private val childList: EntryChildListFeature,
) {
    suspend fun of(entry: Entry): EntryCopyReading {
        val children = chapters.getChaptersByEntryIdAwait(entry.id)
        val consumed = children.count(EntryChapter::read)
        val started = when (val progress = childList.progressLabels(EntryChildProgressRequest(entry, children))) {
            is EntryChildProgressResult.Available -> progress.labels.first().values.maxByOrNull { it.fraction ?: 0f }
            is EntryChildProgressResult.Inapplicable -> null
        }
        return EntryCopyReading(
            consumedCount = consumed,
            totalCount = children.size,
            furthestStarted = started,
            hasTrace = consumed > 0 || started != null || history.getHistoryByEntryId(entry.id).isNotEmpty(),
        )
    }
}
