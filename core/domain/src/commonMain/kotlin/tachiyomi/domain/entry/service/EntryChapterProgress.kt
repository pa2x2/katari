package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.isLockedAt

/** How much of an entry's listed chapters is read, as both its page and the library tell it. */
data class EntryChapterProgress(
    /** Locked chapters included, which are neither in [readCount] nor unread until they open. */
    val totalCount: Int,
    val readCount: Int,
    /** In a versions merge, the shown copy of each unread chapter. */
    val unreadChapterIds: Set<Long>,
) {
    val unreadCount: Int
        get() = unreadChapterIds.size
}

/**
 * The progress of [this] chapters of [entry], read at [now]. A versions merge of [memberIds] counts each chapter once,
 * read when any title's copy is and locked when every copy is.
 */
fun List<EntryChapter>.chapterProgress(
    entry: Entry,
    memberIds: List<Long>,
    reading: MergedReading,
    now: Long,
): EntryChapterProgress {
    val chapters = when (reading.kind) {
        MergeKind.VERSIONS -> versionedForReading(entry, memberIds, reading)
        MergeKind.PARTS -> map { VersionedChapter(listOf(it)) }
    }
    val (read, unread) = chapters.partition(VersionedChapter::read)
    return EntryChapterProgress(
        totalCount = chapters.size,
        readCount = read.size,
        unreadChapterIds = unread
            .filterNot { chapter -> chapter.versions.all { it.isLockedAt(now) } }
            .mapTo(hashSetOf()) { it.shown.id },
    )
}
