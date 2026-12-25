package tachiyomi.domain.entry.model

/**
 * A chapter queued for one [kind] of background work, such as translating it. [setup] is what the work will use,
 * frozen when the chapter was queued and encoded by that kind; a finished item leaves the queue. Only a failed item
 * lacks a setup: one queued automatically while the work still needed setting up.
 */
data class QueuedChapterWork(
    val kind: String,
    val chapterId: Long,
    val entryId: Long,
    val profileId: Long,
    val position: Long,
    val state: State,
    val failure: String?,
    val setup: String?,
    val queuedAt: Long,
) {
    enum class State {
        /** Waits until the chapter is downloaded; fails if its download does. */
        WaitingForDownload,
        Queued,
        Failed,
    }
}
