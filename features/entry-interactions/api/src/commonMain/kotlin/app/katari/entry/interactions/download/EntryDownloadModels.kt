package app.katari.entry.interactions.download

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.i18n.*

enum class EntryDownloadState(val value: Int) {
    NOT_DOWNLOADED(0),
    QUEUE(1),
    DOWNLOADING(2),
    DOWNLOADED(3),
    ERROR(4),

    /**
     * On this device as a download is, but not one to delete: the person put the file there themselves, or keeps the
     * files of its title.
     */
    KEPT(5),

    /** Downloaded, but its files are no longer whole: it opens from its source until downloaded again. */
    DAMAGED(6),
    ;

    /** Whether the chapter opens without its source. */
    val isOnDevice: Boolean get() = this == DOWNLOADED || this == KEPT

    val canDownload: Boolean get() = this == NOT_DOWNLOADED || this == ERROR || this == DAMAGED

    /** Whether there are downloaded files the person may delete. */
    val canDelete: Boolean get() = this == DOWNLOADED || this == DAMAGED
}

data class EntryDownloadStatus(
    val entryType: EntryType,
    val chapterId: Long,
    val state: EntryDownloadState,
    val progress: Int = 0,
    val entryId: Long? = null,
    val sourceId: Long? = null,
    val persistedContentChanged: Boolean = false,
    /** Why the download failed; null in any other [state]. */
    val failure: EntryDownloadFailure? = null,
)

data class EntryDownloadQueueGroup(
    val sourceId: Long,
    val sourceName: String,
    val entryType: EntryType,
    val items: List<EntryDownloadQueueItem>,
) {
    init {
        require(items.all { it.entryType == entryType && it.sourceId == sourceId }) {
            "Download queue group must contain only $entryType items from source $sourceId"
        }
    }
}

data class EntryDownloadIdentity(
    val profileId: Long,
    val entryType: EntryType,
    val entryId: Long,
    val sourceId: Long,
    val childId: Long,
) {
    companion object {
        fun from(entry: Entry, child: EntryChapter): EntryDownloadIdentity {
            require(child.entryId == entry.id) {
                "Download child ${child.id} belongs to entry ${child.entryId}, not ${entry.id}"
            }
            return EntryDownloadIdentity(
                profileId = entry.profileId,
                entryType = entry.type,
                entryId = entry.id,
                sourceId = entry.source,
                childId = child.id,
            )
        }
    }
}

data class EntryDownloadEntryIdentity(
    val profileId: Long,
    val entryType: EntryType,
    val entryId: Long,
) {
    companion object {
        fun from(entry: Entry) = EntryDownloadEntryIdentity(
            profileId = entry.profileId,
            entryType = entry.type,
            entryId = entry.id,
        )
    }
}

data class EntryDownloadQueueItem(
    val identity: EntryDownloadIdentity,
    val state: EntryDownloadState,
    val title: String,
    /** The chapter's name; null for a title that is always one chapter. */
    val subtitle: String?,
    val dateUpload: Long,
    val chapterNumber: Double,
    val progress: Int,
    val progressMax: Int,
    val presentation: EntryDownloadPresentation = EntryDownloadPresentation.forState(state),
) {
    val profileId: Long get() = identity.profileId
    val entryType: EntryType get() = identity.entryType
    val entryId: Long get() = identity.entryId
    val sourceId: Long get() = identity.sourceId
    val childId: Long get() = identity.childId

    init {
        require(progressMax > 0 && progress in 0..progressMax)
        require(presentation.phase.accepts(state)) {
            "Download phase ${presentation.phase} does not match queue state $state"
        }
    }
}

enum class EntryDownloadPhase {
    IDLE,
    QUEUED,
    RESOLVING,
    TRANSFERRING,
    FINALIZING,
    COMPLETED,
    FAILED,
    ;

    internal fun accepts(state: EntryDownloadState): Boolean = when (state) {
        EntryDownloadState.NOT_DOWNLOADED, EntryDownloadState.DAMAGED -> this == IDLE
        EntryDownloadState.QUEUE -> this == QUEUED
        EntryDownloadState.DOWNLOADING -> this == RESOLVING || this == TRANSFERRING || this == FINALIZING
        EntryDownloadState.DOWNLOADED, EntryDownloadState.KEPT -> this == COMPLETED
        EntryDownloadState.ERROR -> this == FAILED
    }
}

sealed interface EntryDownloadProgress {
    data object None : EntryDownloadProgress

    data class Percent(val value: Int) : EntryDownloadProgress {
        init {
            require(value in 0..100)
        }
    }

    data class Units(val completed: Int, val total: Int) : EntryDownloadProgress {
        init {
            require(total > 0)
            require(completed in 0..total)
        }
    }
}

data class EntryDownloadPresentation(
    val phase: EntryDownloadPhase,
    val progress: EntryDownloadProgress = EntryDownloadProgress.None,
    val failure: EntryDownloadFailure? = null,
) {
    init {
        require(failure == null || phase == EntryDownloadPhase.FAILED)
        require(progress == EntryDownloadProgress.None || phase == EntryDownloadPhase.TRANSFERRING)
    }

    companion object {
        fun forState(state: EntryDownloadState): EntryDownloadPresentation = EntryDownloadPresentation(
            phase = when (state) {
                EntryDownloadState.NOT_DOWNLOADED, EntryDownloadState.DAMAGED -> EntryDownloadPhase.IDLE
                EntryDownloadState.QUEUE -> EntryDownloadPhase.QUEUED
                EntryDownloadState.DOWNLOADING -> EntryDownloadPhase.TRANSFERRING
                EntryDownloadState.DOWNLOADED, EntryDownloadState.KEPT -> EntryDownloadPhase.COMPLETED
                EntryDownloadState.ERROR -> EntryDownloadPhase.FAILED
            },
        )
    }
}

sealed interface EntryDownloadMessage {
    data class Text(val value: String) : EntryDownloadMessage

    data class Resource(
        val resource: StringResource,
        val args: List<Any> = emptyList(),
    ) : EntryDownloadMessage
}

/** What the user is told about the queue as a whole, besides what its state says. */
data class EntryDownloadWarning(
    val message: EntryDownloadMessage,
    val timeoutMillis: Long? = null,
    val helpUrl: String? = null,
)

/** What the download is doing; a failed one's reason is its [EntryDownloadPresentation.failure]. */
fun EntryDownloadPresentation.description(): EntryDownloadMessage? = when (phase) {
    EntryDownloadPhase.IDLE -> null
    EntryDownloadPhase.QUEUED -> EntryDownloadMessage.Resource(MR.strings.download_state_queued)
    EntryDownloadPhase.RESOLVING -> EntryDownloadMessage.Resource(MR.strings.download_state_resolving)
    EntryDownloadPhase.TRANSFERRING -> when (val progress = progress) {
        EntryDownloadProgress.None -> EntryDownloadMessage.Resource(MR.strings.download_state_downloading)
        is EntryDownloadProgress.Percent -> EntryDownloadMessage.Resource(
            MR.strings.percent,
            listOf(progress.value),
        )
        is EntryDownloadProgress.Units -> EntryDownloadMessage.Text("${progress.completed}/${progress.total}")
    }
    EntryDownloadPhase.FINALIZING -> EntryDownloadMessage.Resource(MR.strings.download_state_finalizing)
    EntryDownloadPhase.COMPLETED -> EntryDownloadMessage.Resource(MR.strings.label_downloaded)
    EntryDownloadPhase.FAILED -> EntryDownloadMessage.Resource(MR.strings.error)
}
