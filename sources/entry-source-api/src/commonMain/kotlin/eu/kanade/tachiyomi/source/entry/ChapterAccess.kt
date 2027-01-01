package eu.kanade.tachiyomi.source.entry

/**
 * Whether a chapter can be read now, as its source says. A [Locked] or [Scheduled] chapter is listed, but the host
 * doesn't open, count or download it until a refresh finds it [Open] or [Unlocked].
 */
sealed interface ChapterAccess {

    /** Readable without unlocking. */
    data object Open : ChapterAccess

    /** Unlocked through the reader's account with the service, such as bought; read like an open chapter. */
    data object Unlocked : ChapterAccess

    /** Needs unlocking at the service, such as by paying or signing in, before it can be read. */
    data object Locked : ChapterAccess

    /** Locked until [unlockAt], in Unix epoch milliseconds, when it opens on its own. */
    data class Scheduled(val unlockAt: Long) : ChapterAccess
}
