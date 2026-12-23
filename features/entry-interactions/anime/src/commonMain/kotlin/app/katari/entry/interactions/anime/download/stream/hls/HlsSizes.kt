package app.katari.entry.interactions.anime.download.stream.hls

import app.katari.entry.interactions.anime.download.stream.RemoteText
import app.katari.entry.interactions.anime.download.stream.SingleSize
import app.katari.entry.interactions.anime.download.stream.StreamSizes
import app.katari.entry.interactions.anime.download.stream.fetchLength
import app.katari.entry.interactions.anime.download.stream.fetchText
import app.katari.entry.interactions.anime.download.stream.requireRemoteManifest
import app.katari.entry.interactions.anime.download.stream.segments.SegmentFile
import app.katari.video.engine.spi.loading.resolvedRequest
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import tachiyomi.domain.entry.model.PreferredHeight
import java.io.IOException
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.time.Duration.Companion.seconds

/**
 * What the HLS [stream]'s playlists say about its size: how long it lasts, at the bitrate each variant declares. A
 * stream without one is measured by its segments.
 */
internal suspend fun OkHttpClient.hlsSizes(
    stream: VideoStream,
    isDecodable: (codecs: String?) -> Boolean,
): StreamSizes {
    val request = stream.resolvedRequest
    requireRemoteManifest(request)
    val root = fetchText(request)
    if (!isHlsMasterPlaylist(root.text)) {
        val declared = stream.bitrate?.let { bytesAt(it, hlsDurationSeconds(root.text)) }
        return SingleSize(declared ?: sampledHlsBytes(root, request))
    }
    val master = HlsMasterPlaylist(root.text.lines(), root.url)
    // Every variant lasts as long, so one's playlist tells for all.
    val playlist = master.playableVariants(isDecodable).first().url
    val duration = hlsDurationSeconds(fetchText(VideoRequest(playlist.toString(), request.headers)).text)
    return HlsVariantSizes(master, duration, isDecodable)
}

private class HlsVariantSizes(
    private val master: HlsMasterPlaylist,
    private val durationSeconds: Double?,
    private val isDecodable: (codecs: String?) -> Boolean,
) : StreamSizes {
    override val heights: List<Int> = master.playableVariants(isDecodable).mapNotNull(HlsVariant::height).distinct()

    override fun bytes(quality: PreferredHeight): Long? {
        val variant = chooseHlsVariant(master, quality, isDecodable).variant
        return bytesAt(variant.averageBandwidth ?: variant.bandwidth, durationSeconds)
    }
}

/**
 * About how many bytes the segments of the media [playlist] add up to, for one that comes without a bitrate: what its
 * byte ranges say, or else what some segments from all over it average. A slow server answers for some of them only,
 * which then speak for the rest.
 */
private suspend fun OkHttpClient.sampledHlsBytes(playlist: RemoteText, request: VideoRequest): Long? {
    if (hlsDurationSeconds(playlist.text) == null) return null
    val segments = localHlsMediaPlaylist(playlist.text, playlist.url, prefix = "").files
    if (segments.all { it.range != null }) return segments.sumOf { it.range?.count ?: 0L }
    val samples = segments.chunked((segments.size / SAMPLED_SEGMENTS).coerceAtLeast(1)) { it[it.size / 2] }
    val lengths = ConcurrentLinkedQueue<Long>()
    withTimeoutOrNull(SAMPLING_TIME) {
        val places = Semaphore(SAMPLED_AT_ONCE)
        samples.spreadOut().forEach { segment ->
            launch {
                places.withPermit {
                    segmentLength(segment, request)?.let(lengths::add)
                }
            }
        }
    }
    return if (lengths.size <
        minOf(FEWEST_SAMPLES, samples.size)
    ) {
        null
    } else {
        (lengths.average() * segments.size).toLong()
    }
}

/** How long [segment] is; null when the server doesn't say or fails, which the other samples make up for. */
private suspend fun OkHttpClient.segmentLength(segment: SegmentFile, request: VideoRequest): Long? =
    segment.range?.count ?: try {
        fetchLength(VideoRequest(segment.url.toString(), request.headers))
    } catch (_: IOException) {
        null
    } catch (_: HttpException) {
        null
    }

private val LongRange.count: Long get() = last - first + 1

/** The same items with neighbours far apart, so the first few of them already come from the whole list. */
private fun <T> List<T>.spreadOut(): List<T> = indices.groupBy { it % SPREAD }.values.flatten().map(::get)

private const val SPREAD = 4

/** Segments of a scene and of a still differ several times over; this many come within a tenth or so of the whole. */
private const val SAMPLED_SEGMENTS = 24
private const val FEWEST_SAMPLES = 8

/** Each quality of an episode samples its own playlist, from the same server, so none of them takes all of its turns. */
private const val SAMPLED_AT_ONCE = 3
private val SAMPLING_TIME = 8.seconds

private fun bytesAt(bitsPerSecond: Long, seconds: Double?): Long? =
    seconds?.let { (bitsPerSecond * it / 8).toLong() }?.takeIf { it > 0L }

/** How long the media playlist [text] lasts; null for a live one, which has no end yet. */
internal fun hlsDurationSeconds(text: String): Double? {
    val tags = text.lineSequence().mapNotNull { HlsTag.parse(it.trim()) }.toList()
    if (tags.none { it.name == "#EXT-X-ENDLIST" }) return null
    return tags.filter { it.name == "#EXTINF" }.sumOf { it.value.substringBefore(',').toDoubleOrNull() ?: 0.0 }
}
