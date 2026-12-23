package app.katari.entry.interactions.anime.download.stream.hls

import app.katari.entry.interactions.anime.download.stream.RemoteText
import app.katari.entry.interactions.anime.download.stream.SingleSize
import app.katari.entry.interactions.anime.download.stream.StreamSizes
import app.katari.entry.interactions.anime.download.stream.fetchLength
import app.katari.entry.interactions.anime.download.stream.fetchText
import app.katari.entry.interactions.anime.download.stream.requireRemoteManifest
import app.katari.video.engine.spi.loading.resolvedRequest
import eu.kanade.tachiyomi.source.entry.VideoRequest
import eu.kanade.tachiyomi.source.entry.VideoStream
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import okhttp3.OkHttpClient
import tachiyomi.domain.entry.model.PreferredHeight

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
 * byte ranges say, or else what some segments from all over it average.
 */
private suspend fun OkHttpClient.sampledHlsBytes(playlist: RemoteText, request: VideoRequest): Long? = coroutineScope {
    if (hlsDurationSeconds(playlist.text) == null) return@coroutineScope null
    val segments = localHlsMediaPlaylist(playlist.text, playlist.url, prefix = "").files
    val samples = segments.chunked((segments.size / SAMPLED_SEGMENTS).coerceAtLeast(1)) { it[it.size / 2] }
    val lengths = samples
        .map { segment ->
            async {
                segment.range?.let { it.last - it.first + 1 }
                    ?: fetchLength(VideoRequest(segment.url.toString(), request.headers))
            }
        }
        .awaitAll()
        .filterNotNull()
    if (lengths.isEmpty()) null else (lengths.average() * segments.size).toLong()
}

/** Segments of a scene and of a still differ several times over; this many come within a tenth or so of the whole. */
private const val SAMPLED_SEGMENTS = 24

private fun bytesAt(bitsPerSecond: Long, seconds: Double?): Long? =
    seconds?.let { (bitsPerSecond * it / 8).toLong() }?.takeIf { it > 0L }

/** How long the media playlist [text] lasts; null for a live one, which has no end yet. */
internal fun hlsDurationSeconds(text: String): Double? {
    val tags = text.lineSequence().mapNotNull { HlsTag.parse(it.trim()) }.toList()
    if (tags.none { it.name == "#EXT-X-ENDLIST" }) return null
    return tags.filter { it.name == "#EXTINF" }.sumOf { it.value.substringBefore(',').toDoubleOrNull() ?: 0.0 }
}
