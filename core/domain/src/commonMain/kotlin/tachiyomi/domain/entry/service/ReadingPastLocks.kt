package tachiyomi.domain.entry.service

import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.isLockedAt

/** A chapter reading reaches, and the [lockedAfter] chapters between it and the next one reading reaches. */
data class ReadableChapter(
    val chapter: EntryChapter,
    /** In reading order; reading skips them, so the chapter's end says so, or says the next is locked at the last one. */
    val lockedAfter: List<EntryChapter>,
)

/**
 * [this] chapters, in reading order, without the ones locked at [now], except where [kept] says a chapter stays, such as
 * the one being opened. Locked chapters before the first one left are dropped, since reading never goes back to them.
 */
fun List<EntryChapter>.readingPastLocks(now: Long, kept: (EntryChapter) -> Boolean): List<ReadableChapter> {
    val readable = mutableListOf<ReadableChapter>()
    forEach { chapter ->
        if (chapter.isLockedAt(now) && !kept(chapter)) {
            readable.lastOrNull()?.let {
                readable[readable.lastIndex] = it.copy(lockedAfter = it.lockedAfter + chapter)
            }
        } else {
            readable += ReadableChapter(chapter, lockedAfter = emptyList())
        }
    }
    return readable
}
