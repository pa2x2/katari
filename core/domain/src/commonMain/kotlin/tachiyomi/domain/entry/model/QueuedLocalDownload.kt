package tachiyomi.domain.entry.model

/** A chapter of a local title that waits to be downloaded from the sync server. */
data class QueuedLocalDownload(
    val chapterId: Long,
    val entryId: Long,
    val profileId: Long,
)
