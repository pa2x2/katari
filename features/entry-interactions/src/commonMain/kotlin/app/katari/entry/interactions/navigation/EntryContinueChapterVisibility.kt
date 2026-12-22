package app.katari.entry.interactions.navigation

import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadState
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.domain.entry.service.MergeKind
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.readInAnotherLanguage
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID

/**
 * Narrows what Continue picks from to the chapters the entry's list shows, so neither saved progress nor the first
 * unread chapter can land on one the list's filters hide. Every Continue path, single or batched, passes through here.
 * The chapters excluded scanlators and hidden languages leave out don't reach it: the repository reads Continue's
 * chapters without them.
 */
internal class EntryContinueChapterVisibility(
    private val libraryPreferences: LibraryPreferences,
    private val downloadRuntime: EntryDownloadRuntimeFeature,
) {
    /**
     * [listOwner] is the entry whose list is shown, the target for a merge, so its filters apply to every member's
     * chapters. [owners] are the entries the chapters belong to.
     */
    fun shown(listOwner: Entry, owners: List<Entry>, input: EntryContinuePreparedInput): EntryContinuePreparedInput {
        val filters = filters(listOwner)
        if (!filters.active) return input
        val downloadedIds = if (filters.downloaded != TriState.DISABLED) {
            downloadedChapterIds(owners, input.chapters)
        } else {
            emptySet()
        }
        val reading = MergedReading.fromProgress(input.mergeKind, listOwner, input.chapters, input.progressStates)
        val chapterIds = filters.shownIds(input.chapters, reading) { chapter ->
            chapter.id in downloadedIds
        }.toMutableSet()
        if (input.mergeKind == MergeKind.PARTS) {
            // The filters can take away the read copy that tells a chapter is done, and leave the other languages'
            chapterIds -=
                input.chapters.readInAnotherLanguage() - input.progressStates.mapNotNullTo(hashSetOf()) { it.chapterId }
        }
        return input.copy(
            chapters = input.chapters.filter { it.id in chapterIds },
            progressStates = input.progressStates.filter { it.chapterId == null || it.chapterId in chapterIds },
        )
    }

    /** Whether [listOwner]'s list shows every chapter, so [shown] leaves its input as it is. */
    fun showsEveryChapter(listOwner: Entry): Boolean = !filters(listOwner).active

    private fun filters(listOwner: Entry) = EntryChapterFilters(listOwner, libraryPreferences.downloadedOnly.get())

    private fun downloadedChapterIds(owners: List<Entry>, chapters: List<EntryChapter>): Set<Long> {
        val ownerById = owners.associateBy(Entry::id)
        return chapters.groupBy(EntryChapter::entryId).flatMapTo(hashSetOf()) { (ownerId, ownerChapters) ->
            val owner = ownerById[ownerId] ?: return@flatMapTo emptyList()
            if (owner.source == LOCAL_SOURCE_ID) return@flatMapTo ownerChapters.map(EntryChapter::id)
            downloadRuntime.statuses(owner, ownerChapters).orEmpty()
                .filterValues { it.state == EntryDownloadState.DOWNLOADED }
                .keys
        }
    }
}
