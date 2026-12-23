package app.katari.entry.interactions.anime.download.quality

import app.katari.entry.interactions.anime.download.stream.StreamSizes
import app.katari.entry.interactions.anime.download.stream.dash.dashSizes
import app.katari.entry.interactions.anime.download.stream.fileSizes
import app.katari.entry.interactions.anime.download.stream.hls.hlsSizes
import app.katari.entry.interactions.anime.download.stream.isDecodableOnDevice
import app.katari.entry.interactions.anime.stream.StreamTypeProbe
import app.katari.entry.interactions.anime.stream.pickPreferredSourceQuality
import app.katari.entry.interactions.anime.stream.playableCandidates
import app.katari.entry.interactions.anime.stream.sourceQualityHeight
import app.katari.entry.interactions.anime.stream.streamHeight
import app.katari.video.engine.spi.loading.resolvedRequest
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoStreamType
import eu.kanade.tachiyomi.source.media.copy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.runningFold
import kotlinx.coroutines.withTimeoutOrNull
import logcat.LogPriority
import okhttp3.OkHttpClient
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.PreferredHeight
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** One quality an episode can be downloaded in; [sizeBytes] is about what it takes, null when the site doesn't tell. */
internal class DownloadQuality(val height: PreferredHeight, val sizeBytes: Long?)

/** The qualities known so far; [measuring] while the size of some is still being asked for. */
internal class DownloadQualityListing(val qualities: List<DownloadQuality>, val measuring: Boolean)

/**
 * The qualities the download window offers: every height the site names for the episode or, when it names one or none,
 * those inside the stream a download takes. Without any height, the highest, the default and the smallest.
 */
internal class DownloadQualities(
    private val client: OkHttpClient,
    private val streamTypeProbe: StreamTypeProbe,
    private val hardwareDecoding: () -> Boolean,
) {
    /**
     * The qualities of [episode], which [source] listed as [playback]: first without their sizes, then with each size
     * as the site tells it.
     */
    fun of(
        source: UnifiedSource,
        episode: SEntryChapter,
        playback: PlaybackDescriptor,
    ): Flow<DownloadQualityListing> = flow {
        coroutineScope {
            val streams = playableCandidates(source, playback.streams)
            val measured = HashMap<VideoStream, Deferred<StreamSizes?>>()
            fun measure(quality: PreferredHeight): Deferred<StreamSizes?>? =
                rankDownloadStreams(streams, playback.selection.streamKey, quality).firstOrNull()
                    ?.let { stream -> measured.getOrPut(stream) { async { inTime(SIZE_LIMIT) { sizesOf(stream) } } } }

            // Each of the source's qualities has streams of its own, which it only tells when asked for that one.
            fun measureSourceQuality(key: String, quality: PreferredHeight) = async {
                inTime(SIZE_LIMIT) {
                    val asked = playback.selection.copy(sourceQualityKey = key)
                    val listed = (source.getMedia(episode, asked) as? EntryMedia.Playback)?.descriptor
                    listed
                        ?.let {
                            rankDownloadStreams(playableCandidates(source, it.streams), it.selection.streamKey, quality)
                        }
                        ?.firstOrNull()
                        ?.let { sizesOf(it) }
                }
            }

            val named = (
                streams.mapNotNull(::streamHeight) + playback.sourceQualities.mapNotNull(::sourceQualityHeight)
                ).distinct()
            val variants = if (named.size > 1) {
                emptyList()
            } else {
                val stream = measure(PreferredHeight.DownloadDefault)
                inTime(HEIGHTS_LIMIT) { stream?.await() }?.heights.orEmpty()
            }
            val heights = if (variants.size > 1) variants else named.ifEmpty { variants }
            val offered = heights.sortedDescending().map(PreferredHeight::Near).ifEmpty { UNKNOWN_HEIGHTS }
            val sizes = offered.map { quality ->
                val sourceQuality = pickPreferredSourceQuality(playback.sourceQualities, quality)
                val size = if (sourceQuality == null || sourceQuality == playback.selection.sourceQualityKey) {
                    measure(quality)
                } else {
                    measureSourceQuality(sourceQuality, quality)
                }
                flow { emit(quality to size?.await()?.bytes(quality)) }
            }
            emitAll(
                sizes.merge()
                    .runningFold(emptyMap<PreferredHeight, Long?>()) { known, size -> known + size }
                    .map { known ->
                        DownloadQualityListing(
                            qualities = offered.map { DownloadQuality(it, known[it]) },
                            measuring = known.size < offered.size,
                        )
                    },
            )
        }
    }

    /** What [ask] learns, or null when it fails or takes longer than [limit]: the window does without it. */
    private suspend fun <T> inTime(limit: Duration, ask: suspend () -> T?): T? = try {
        withTimeoutOrNull(limit) { ask() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.DEBUG, e) { "Couldn't tell the size of a download" }
        null
    }

    private suspend fun sizesOf(stream: VideoStream): StreamSizes? {
        if (stream.request == null) return null
        val typed = streamTypeProbe.typed(stream)
        val hardware = hardwareDecoding()
        return when (typed.type) {
            VideoStreamType.PROGRESSIVE -> client.fileSizes(typed.resolvedRequest)
            VideoStreamType.HLS -> client.hlsSizes(typed) { isDecodableOnDevice(it, hardware) }
            VideoStreamType.DASH -> client.dashSizes(typed.resolvedRequest) { isDecodableOnDevice(it.codecs, hardware) }
            VideoStreamType.UNKNOWN -> null
        }
    }

    companion object {
        /** The window can't list the qualities before it knows the heights, so it doesn't wait long for them. */
        private val HEIGHTS_LIMIT = 5.seconds
        private val SIZE_LIMIT = 15.seconds
        private val UNKNOWN_HEIGHTS =
            listOf(PreferredHeight.Highest, PreferredHeight.DownloadDefault, PreferredHeight.Lowest)

        /** What there is to pick from for an episode the source couldn't list. */
        val Unlisted: DownloadQualityListing =
            DownloadQualityListing(UNKNOWN_HEIGHTS.map { DownloadQuality(it, sizeBytes = null) }, measuring = false)
    }
}
