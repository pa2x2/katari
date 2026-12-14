package app.katari.entry.interactions.chapterwork.queue

import app.katari.entry.interactions.chapterwork.EntryChapterWorkFailure
import app.katari.entry.interactions.chapterwork.EntryChapterWorkKind
import tachiyomi.domain.entry.model.QueuedChapterWork
import tachiyomi.domain.entry.repository.EntryChapterWorkQueueRepository

/** Stores why a queued chapter failed in the queue's failure column, and reads it back. */
internal object EntryChapterWorkFailureCodec {
    private const val DOWNLOAD_FAILED = "download_failed"
    private const val DOWNLOAD_MISSING = "download_missing"
    private const val SETUP_REQUIRED = "setup_required"
    private const val ERROR_PREFIX = "error:"

    fun encode(failure: EntryChapterWorkFailure): String = when (failure) {
        EntryChapterWorkFailure.DownloadFailed -> DOWNLOAD_FAILED
        EntryChapterWorkFailure.DownloadMissing -> DOWNLOAD_MISSING
        EntryChapterWorkFailure.SetupRequired -> SETUP_REQUIRED
        is EntryChapterWorkFailure.Error -> ERROR_PREFIX + failure.message.orEmpty()
    }

    fun decode(value: String?): EntryChapterWorkFailure = when (value) {
        DOWNLOAD_FAILED -> EntryChapterWorkFailure.DownloadFailed
        DOWNLOAD_MISSING -> EntryChapterWorkFailure.DownloadMissing
        SETUP_REQUIRED -> EntryChapterWorkFailure.SetupRequired
        else -> EntryChapterWorkFailure.Error(value?.removePrefix(ERROR_PREFIX)?.takeIf { it.isNotEmpty() })
    }
}

internal suspend fun EntryChapterWorkQueueRepository.fail(
    kind: EntryChapterWorkKind,
    chapterId: Long,
    failure: EntryChapterWorkFailure,
) = setState(kind.id, chapterId, QueuedChapterWork.State.Failed, EntryChapterWorkFailureCodec.encode(failure))

internal val QueuedChapterWork.workKind: EntryChapterWorkKind
    get() = EntryChapterWorkKind(kind)
