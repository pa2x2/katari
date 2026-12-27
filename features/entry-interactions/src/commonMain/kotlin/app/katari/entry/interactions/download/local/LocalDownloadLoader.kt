package app.katari.entry.interactions.download.local

import dev.zacsweers.metro.Inject
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.QueuedLocalDownload
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

@Inject
internal class LocalDownloadLoader(
    private val entryRepository: EntryRepository,
    private val chapterRepository: EntryChapterRepository,
) {
    /** Those of [stored] that still exist, in the same order. */
    suspend fun load(stored: List<QueuedLocalDownload>): List<LocalDownload> {
        val entries = stored.groupBy { it.profileId }.flatMap { (profileId, downloads) ->
            entryRepository.getEntriesByIds(downloads.map { it.entryId }.distinct(), profileId)
        }.associateBy(Entry::id)
        val chapters = chapterRepository.getChaptersByEntryIdsAwait(entries.keys.toList()).associateBy(EntryChapter::id)
        return stored.mapNotNull { queued ->
            LocalDownload(
                entry = entries[queued.entryId] ?: return@mapNotNull null,
                chapter = chapters[queued.chapterId] ?: return@mapNotNull null,
            )
        }
    }
}
