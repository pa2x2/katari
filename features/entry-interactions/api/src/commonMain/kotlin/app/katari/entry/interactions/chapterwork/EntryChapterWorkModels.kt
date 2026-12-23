package app.katari.entry.interactions.chapterwork

import app.katari.translation.api.engine.TranslationEngineFailure

/** Where a chapter stands with one kind of background work. A chapter with none of these has none of it done. */
sealed interface EntryChapterWorkStatus {
    /** Queued to be worked on once its download finishes. */
    data object WaitingForDownload : EntryChapterWorkStatus

    data object Queued : EntryChapterWorkStatus

    data class Working(val progress: EntryChapterWorkProgress) : EntryChapterWorkStatus

    /** The chapter's result is stored with its download. */
    data object Done : EntryChapterWorkStatus

    data class Failed(val failure: EntryChapterWorkFailure) : EntryChapterWorkStatus
}

/** Why a chapter's work was not done. */
sealed interface EntryChapterWorkFailure {
    /** The chapter was waiting for a download that failed. */
    data object DownloadFailed : EntryChapterWorkFailure

    /** The chapter's download was cancelled, lost or deleted before the work was done. */
    data object DownloadMissing : EntryChapterWorkFailure

    /** The work with the queued setup needs something from the user first, such as a model. */
    data object SetupRequired : EntryChapterWorkFailure

    /**
     * The engine couldn't translate the chapter. [progress] says which pages were translated before that and are kept,
     * or is null when none were.
     */
    data class TranslationEngineFailed(
        val failure: TranslationEngineFailure,
        val progress: EntryChapterWorkProgress?,
    ) : EntryChapterWorkFailure

    /** The work failed; [message] explains why when known. */
    data class Error(val message: String?) : EntryChapterWorkFailure
}

/** [done] of [total] pages of the chapter being worked on are processed. */
data class EntryChapterWorkProgress(
    val done: Int,
    val total: Int,
)

/** A chapter in one kind's queue, in processing order. */
data class EntryChapterWorkQueueItem(
    val entryId: Long,
    val chapterId: Long,
    val status: EntryChapterWorkStatus,
)

/** What a kind's queued chapters wait for before they are worked on. [Wifi] and [Charger] are the kind's own rules. */
enum class EntryChapterWorkWaiting {
    Charger,
    Wifi,
    Network,
}
