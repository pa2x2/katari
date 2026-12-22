package eu.kanade.tachiyomi.ui.reader.model

import app.katari.core.image.progressive.ProgressiveImageState
import app.katari.entry.interactions.runtime.usage.SourceWait
import eu.kanade.tachiyomi.source.model.Page
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import java.io.InputStream

internal open class ReaderPage(
    index: Int,
    url: String = "",
    imageUrl: String? = null,
    musicKey: String? = null,
    var stream: (() -> InputStream)? = null,
) : Page(index, url, imageUrl, null) {
    init {
        this.musicKey = musicKey
    }

    open lateinit var chapter: ReaderChapter

    /** The time spent waiting on the source for the page's image: its link and its bytes. */
    val sourceWait by lazy { SourceWait(chapter.openingTime) }

    private val progressiveImageSession = MutableStateFlow<StateFlow<ProgressiveImageState>?>(null)

    val progressiveImageState: Flow<ProgressiveImageState?> = progressiveImageSession.flatMapLatest { session ->
        session ?: flowOf(null)
    }

    fun setProgressiveImageSession(session: StateFlow<ProgressiveImageState>?) {
        progressiveImageSession.value = session
    }

    fun releaseProgressivePreviewAfterFinalImageReady() {
        if (progressiveImageSession.value?.value?.holdsReplayableAnimation != true) {
            progressiveImageSession.value = null
        }
    }
}
