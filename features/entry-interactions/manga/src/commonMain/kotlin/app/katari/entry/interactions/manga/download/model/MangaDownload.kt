package app.katari.entry.interactions.manga.download.model

import app.katari.entry.interactions.download.EntryDownloadFailure
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import kotlin.time.Duration.Companion.milliseconds

internal data class MangaDownload(
    val source: UnifiedSource,
    val entry: Entry,
    val chapter: EntryChapter,
) {
    @Transient
    private val pagesFlow = MutableStateFlow<List<MangaDownloadPage>?>(null)
    var pages: List<MangaDownloadPage>?
        get() = pagesFlow.value
        set(pages) {
            pagesFlow.value = pages
        }
    var failure: EntryDownloadFailure? = null

    val totalProgress: Int
        get() = pages?.sumOf(MangaDownloadPage::progress) ?: 0

    val downloadedImages: Int
        get() = pages?.count(MangaDownloadPage::isDownloaded) ?: 0

    @Transient
    private val _statusFlow = MutableStateFlow(DownloadState.NOT_DOWNLOADED)

    @Transient
    val statusFlow = _statusFlow.asStateFlow()
    var status: DownloadState
        get() = _statusFlow.value
        set(status) {
            _statusFlow.value = status
        }

    /** For one that leaves the queue: unless it has come, nothing of it is left to show, whether it failed or not. */
    fun markCancelled() {
        if (status != DownloadState.DOWNLOADED) status = DownloadState.NOT_DOWNLOADED
    }

    @Transient
    val progressFlow = pagesFlow
        .flatMapLatest { pages ->
            if (pages == null) {
                flowOf(0)
            } else {
                combine(pages.map(MangaDownloadPage::progressFlow)) { it.average().toInt() }
            }
        }
        .distinctUntilChanged()
        .debounce(50.milliseconds)

    val progress: Int
        get() {
            val pages = pages ?: return 0
            return pages.map(MangaDownloadPage::progress).average().toInt()
        }
}
