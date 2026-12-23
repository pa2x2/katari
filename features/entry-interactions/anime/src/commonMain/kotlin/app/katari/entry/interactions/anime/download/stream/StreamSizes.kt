package app.katari.entry.interactions.anime.download.stream

import eu.kanade.tachiyomi.source.entry.VideoRequest
import okhttp3.OkHttpClient
import tachiyomi.domain.entry.model.PreferredHeight

/** What a stream says, before it is downloaded, about how much a download of it takes. */
internal interface StreamSizes {
    /** The heights inside it to choose between; empty for a stream of one size. */
    val heights: List<Int>

    /** About how many bytes a download in [quality] takes; null when the stream doesn't tell. */
    fun bytes(quality: PreferredHeight): Long?
}

internal class SingleSize(private val bytes: Long?) : StreamSizes {
    override val heights: List<Int> = emptyList()
    override fun bytes(quality: PreferredHeight): Long? = bytes
}

internal suspend fun OkHttpClient.fileSizes(request: VideoRequest): StreamSizes = SingleSize(fetchLength(request))
