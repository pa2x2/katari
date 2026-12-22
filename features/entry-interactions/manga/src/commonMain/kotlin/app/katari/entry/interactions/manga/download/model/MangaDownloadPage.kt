package app.katari.entry.interactions.manga.download.model

import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One page of a queued chapter download: where its image comes from, and how far its download has got. Receives the
 * byte progress of the source's image call as its [ProgressListener].
 */
internal class MangaDownloadPage(
    val index: Int,
    val url: String,
    var imageUrl: String?,
    val musicKey: String? = null,
) : ProgressListener {

    /** The page's 1-based number, which names its image file. */
    val number: Int
        get() = index + 1

    private val _progressFlow = MutableStateFlow(0)

    /** Download progress in percent, or -1 while the image's size is unknown. */
    val progressFlow: StateFlow<Int> = _progressFlow.asStateFlow()
    var progress: Int
        get() = _progressFlow.value
        set(value) {
            _progressFlow.value = value
        }

    // Written by the page's download job and read by the queue's progress reporting on other threads.
    private val downloaded = MutableStateFlow(false)

    /** Whether the page's image is stored in the chapter's download directory. */
    var isDownloaded: Boolean
        get() = downloaded.value
        set(value) {
            downloaded.value = value
        }

    override fun update(bytesRead: Long, contentLength: Long, done: Boolean) {
        progress = if (contentLength > 0) {
            (100 * bytesRead / contentLength).toInt()
        } else {
            -1
        }
    }

    fun toEntryImagePage(): EntryImagePage = EntryImagePage(index, url, imageUrl, musicKey)
}
