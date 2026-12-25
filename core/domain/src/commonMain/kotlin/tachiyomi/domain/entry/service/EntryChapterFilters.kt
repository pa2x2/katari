package tachiyomi.domain.entry.service

import eu.kanade.tachiyomi.source.entry.ChapterKind
import tachiyomi.core.common.preference.TriState
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.isLockedAt
import tachiyomi.domain.util.applyFilter
import kotlin.time.Clock

/**
 * The filters an entry's chapter list applies. Continue, the readers' "skip filtered" and the player's next and
 * previous episode follow the same ones, so none of them lands on a chapter the list hides.
 *
 * [downloadedOnly] is the global "Downloaded only" setting, which turns the Downloaded filter on for every entry. The
 * Locked filter tells chapters apart by whether they are locked at [now].
 */
class EntryChapterFilters(
    private val entry: Entry,
    downloadedOnly: Boolean,
    private val now: Long = Clock.System.now().toEpochMilliseconds(),
) {
    val unread: TriState = entry.unreadFilter
    val downloaded: TriState = if (downloadedOnly) TriState.ENABLED_IS else entry.downloadedFilter
    val bookmarked: TriState = entry.bookmarkedFilter
    val filler: TriState = entry.fillerFilter
    val locked: TriState = entry.lockedFilter

    val active: Boolean
        get() = listOf(unread, downloaded, bookmarked, filler, locked).any { it != TriState.DISABLED }

    /** [isDownloaded] is asked only while the Downloaded filter is on; a local entry's chapters count as downloaded. */
    fun shows(chapter: EntryChapter, isDownloaded: () -> Boolean): Boolean {
        return applyFilter(unread) { !chapter.read } &&
            applyFilter(bookmarked) { chapter.bookmark } &&
            applyFilter(filler) { chapter.kind == ChapterKind.FILLER } &&
            applyFilter(locked) { chapter.isLockedAt(now) } &&
            applyFilter(downloaded, isDownloaded)
    }

    /**
     * The IDs of the [chapters] the list shows. A versions merge filters each chapter as one, whichever title holds a
     * copy: it is read, bookmarked or downloaded when any copy is, locked when every copy is, and the Downloaded filter keeps only the downloaded
     * copies, so the row shows one of those. [isDownloaded] is asked only while the Downloaded filter is on.
     */
    fun shownIds(
        chapters: List<EntryChapter>,
        reading: MergedReading,
        isDownloaded: (EntryChapter) -> Boolean,
    ): Set<Long> {
        if (reading.kind == MergeKind.PARTS) {
            return chapters.filter { chapter -> shows(chapter) { isDownloaded(chapter) } }.mapTo(hashSetOf()) { it.id }
        }
        val memberIds = chapters.map(EntryChapter::entryId).distinct()
        return chapters.versionedForReading(entry, memberIds, reading).flatMapTo(hashSetOf()) { chapter ->
            val downloadedCopies = if (downloaded !=
                TriState.DISABLED
            ) {
                chapter.versions.filter(isDownloaded)
            } else {
                emptyList()
            }
            val shown = applyFilter(unread) { !chapter.read } &&
                applyFilter(bookmarked) { chapter.versions.any(EntryChapter::bookmark) } &&
                applyFilter(filler) { chapter.shown.kind == ChapterKind.FILLER } &&
                applyFilter(locked) { chapter.versions.all { it.isLockedAt(now) } } &&
                applyFilter(downloaded) { downloadedCopies.isNotEmpty() }
            when {
                !shown -> emptyList()
                downloaded == TriState.ENABLED_IS -> downloadedCopies.map(EntryChapter::id)
                else -> chapter.versions.map(EntryChapter::id)
            }
        }
    }
}
