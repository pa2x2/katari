package eu.kanade.tachiyomi.source.model

import android.net.Uri
import eu.kanade.tachiyomi.network.ProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
open class Page(
    val index: Int,
    val url: String = "",
    var imageUrl: String? = null,
    @Transient var uri: Uri? = null, // Deprecated but can't be deleted due to extensions
) : ProgressListener {

    /**
     * A page without a number: the app numbers a chapter's pages by their place in the list.
     *
     * @since tachiyomix 1.7
     */
    // Upstream's is a primary constructor, which Kotlin also gives a version without parameters
    @JvmOverloads
    constructor(
        url: String = "",
        imageUrl: String? = null,
        musicKey: String? = null,
    ) : this(index = 0, url = url, imageUrl = imageUrl) {
        this.musicKey = musicKey
    }

    /**
     * Key of the music playing while this page is shown, turned into a request with
     * [musicRequest][eu.kanade.tachiyomi.source.online.HttpSource.musicRequest] right before it's played or
     * downloaded. It must stay valid as long as the page list is cached, so it can't be a url that expires.
     *
     * Consecutive pages with the same key are one track; a different key starts a new one. `null` for no
     * music, which stops the track playing when the page is shown.
     *
     * @see SChapter.hasMusic
     * @since tachiyomix 1.7
     */
    // Not serialized: that would change the constructor a serializable subclass in a 1.6 extension calls
    @Transient
    var musicKey: String? = null

    val number: Int
        get() = index + 1

    @Transient
    private val _statusFlow = MutableStateFlow<State>(State.Queue)

    @Transient
    val statusFlow = _statusFlow.asStateFlow()
    var status: State
        get() = _statusFlow.value
        set(value) {
            _statusFlow.value = value
        }

    @Transient
    private val _progressFlow = MutableStateFlow(0)

    @Transient
    val progressFlow = _progressFlow.asStateFlow()
    var progress: Int
        get() = _progressFlow.value
        set(value) {
            _progressFlow.value = value
        }

    override fun update(bytesRead: Long, contentLength: Long, done: Boolean) {
        progress = if (contentLength > 0) {
            (100 * bytesRead / contentLength).toInt()
        } else {
            -1
        }
    }

    sealed interface State {
        data object Queue : State
        data object LoadPage : State
        data object DownloadImage : State
        data object Ready : State
        data class Error(val error: Throwable) : State
    }
}
