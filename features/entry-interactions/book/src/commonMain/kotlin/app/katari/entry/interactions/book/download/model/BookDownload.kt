package app.katari.entry.interactions.book.download.model

import dev.icerock.moko.resources.StringResource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter

internal data class BookDownload(
    val entry: Entry,
    val chapter: EntryChapter,
) {
    private val _statusFlow = MutableStateFlow(State.NOT_DOWNLOADED)
    val statusFlow = _statusFlow.asStateFlow()
    var status: State
        get() = _statusFlow.value
        set(value) {
            _statusFlow.value = value
        }

    /** For one that leaves the queue: unless it has come, nothing of it is left to show, whether it failed or not. */
    fun markCancelled() {
        if (status != State.DOWNLOADED) status = State.NOT_DOWNLOADED
    }

    private val _progressFlow = MutableStateFlow(0)
    val progressFlow = _progressFlow.asStateFlow()
    var progress: Int
        get() = _progressFlow.value
        set(value) {
            _progressFlow.value = value.coerceIn(0, 100)
        }

    private val _failureFlow = MutableStateFlow<BookDownloadFailure?>(null)
    val failureFlow = _failureFlow.asStateFlow()
    var failure: BookDownloadFailure?
        get() = _failureFlow.value
        set(value) {
            _failureFlow.value = value
        }

    enum class State {
        NOT_DOWNLOADED,
        QUEUE,
        RESOLVING,
        DOWNLOADING,
        FINALIZING,
        DOWNLOADED,
        ERROR,
        ;

        val isActive: Boolean
            get() = this == RESOLVING || this == DOWNLOADING || this == FINALIZING
    }
}

internal data class BookDownloadFailure(
    val reason: Reason,
    val message: String? = null,
    /** What the source, or downloading what it gave, raised; shown in place of [reason] where it says more. */
    val error: Throwable? = null,
    /** Why this very book can't be read, shown in place of [reason]. */
    val explanation: StringResource? = null,
) {
    enum class Reason {
        SOURCE_NOT_FOUND,
        CONTENT_UNAVAILABLE,
        UNSUPPORTED_FORMAT,
        AMBIGUOUS_RESOURCE,
        STORAGE,
        INTEGRITY,
        NETWORK,
        UNKNOWN,
    }
}
