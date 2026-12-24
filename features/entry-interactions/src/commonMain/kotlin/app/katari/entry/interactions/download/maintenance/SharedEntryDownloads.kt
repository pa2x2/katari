package app.katari.entry.interactions.download.maintenance

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryRepository

/**
 * Tells which downloads another title still needs. Downloads are stored by source and title, so every profile that has
 * a title uses the same files, and what one profile no longer needs may be what another keeps.
 */
internal class SharedEntryDownloads(
    private val entryRepository: EntryRepository,
    private val chapterRepository: EntryChapterRepository,
) {
    /**
     * Whether the downloads of [entry] stay when it goes. While it is in its library, only the person asks for them to
     * be deleted, so they don't. Once it left, they stay for a title in another library; once it was deleted, nobody
     * asked about downloads at all, so they also stay for one outside a library that was opened, which it has to be
     * before anything of it can be downloaded.
     */
    suspend fun stay(entry: Entry): Boolean {
        val stored = entryRepository.getEntryById(entry.id, entry.profileId)
        if (stored?.favorite == true) return false
        return entryRepository.getEntriesSharingDownloads(entry).any { other ->
            other.favorite ||
                (stored == null && chapterRepository.getChaptersByEntryIdAwait(other.id).isNotEmpty())
        }
    }

    /** The other titles in a library that use the downloads of [entry], which [stay] for them once it left its own. */
    suspend fun inLibraries(entry: Entry): List<Entry> =
        entryRepository.getEntriesSharingDownloads(entry).filter(Entry::favorite)

    /** Those of [chapters] of [entry] that a title in another library has [stillWanted], and so stay downloaded. */
    suspend fun wantedElsewhere(
        entry: Entry,
        chapters: List<EntryChapter>,
        stillWanted: (EntryChapter) -> Boolean,
    ): List<EntryChapter> {
        val wantedUrls = inLibraries(entry)
            .flatMap { other -> chapterRepository.getChaptersByEntryIdAwait(other.id) }
            .filter(stillWanted)
            .mapTo(mutableSetOf(), EntryChapter::url)
        return chapters.filter { it.url in wantedUrls }
    }
}
