package tachiyomi.data.entry

import eu.kanade.tachiyomi.source.entry.ChapterAccess

// `chapters.access` keeps Mihon 1.7's codes, which backups (both Katari's and Mihon's) and sync records carry too:
// 0 open, 1 unlocked, 2 locked, 3 scheduled, with `chapters.unlock_at` holding a scheduled chapter's time.

fun ChapterAccess.toColumn(): Long = when (this) {
    ChapterAccess.Open -> 0
    ChapterAccess.Unlocked -> 1
    ChapterAccess.Locked -> 2
    is ChapterAccess.Scheduled -> 3
}

val ChapterAccess.unlockAtColumn: Long?
    get() = (this as? ChapterAccess.Scheduled)?.unlockAt

/** The access stored as [code], locked for anything that can't be read back, so it's never taken for open. */
fun chapterAccess(code: Long, unlockAt: Long?): ChapterAccess = when (code) {
    0L -> ChapterAccess.Open
    1L -> ChapterAccess.Unlocked
    3L -> unlockAt?.let(ChapterAccess::Scheduled) ?: ChapterAccess.Locked
    else -> ChapterAccess.Locked
}
