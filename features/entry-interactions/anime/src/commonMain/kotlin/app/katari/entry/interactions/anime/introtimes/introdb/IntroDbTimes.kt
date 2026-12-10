package app.katari.entry.interactions.anime.introtimes.introdb

import app.katari.entry.interactions.anime.introtimes.theintrodb.MediaTimesSource
import app.katari.entry.interactions.anime.mediamatch.MediaEpisode
import app.katari.entry.interactions.anime.mediamatch.season
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.HttpException
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.await
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import eu.kanade.tachiyomi.source.entry.PlaybackMarkerKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import tachiyomi.domain.entry.model.MatchedMedia

/** Asks IntroDB for the intro, recap and credits times viewers submitted, without an account. */
@Inject
@SingleIn(AppScope::class)
internal class IntroDbTimes(private val networkHelper: NetworkHelper) : MediaTimesSource {

    override val name = "IntroDB"

    override suspend fun fetch(
        media: MatchedMedia,
        episode: MediaEpisode?,
        lengthMs: Long,
    ): List<PlaybackMarker> {
        // IntroDB knows series and films only by their IMDb id, and episodes only by season and number.
        val imdbId = media.imdbId ?: return emptyList()
        val url = ENDPOINT.toHttpUrl().newBuilder().apply {
            addQueryParameter("imdb_id", imdbId)
            when (episode) {
                is MediaEpisode.InSeason -> {
                    addQueryParameter("season", episode.season.toString())
                    addQueryParameter("episode", episode.episode.toString())
                }
                is MediaEpisode.Running -> return emptyList()
                null -> addQueryParameter("is_movie", "true")
            }
        }.build()
        // An episode or film IntroDB has nothing for is answered with empty segments, not an error.
        return networkHelper.client.newCall(GET(url)).await().use { response ->
            if (!response.isSuccessful) throw HttpException(response.code)
            introDbMarkers(withContext(Dispatchers.IO) { response.body.string() }, lengthMs)
        }
    }

    private companion object {
        const val ENDPOINT = "https://api.introdb.app/segments"
    }
}

/**
 * The markers in an IntroDB answer for an episode or film [lengthMs] long. Its scene after the credits is part of the
 * story, so it is never offered for skipping.
 */
internal fun introDbMarkers(body: String, lengthMs: Long): List<PlaybackMarker> {
    val segments = json.decodeFromString<SegmentsResponse>(body)
    return listOfNotNull(
        segments.intro?.toMarker(PlaybackMarkerKind.INTRO, lengthMs),
        segments.recap?.toMarker(PlaybackMarkerKind.RECAP, lengthMs),
        segments.outro?.toMarker(PlaybackMarkerKind.OUTRO, lengthMs),
    )
}

private fun Segment.toMarker(kind: PlaybackMarkerKind, lengthMs: Long): PlaybackMarker? {
    // An intro or recap without a start opens the episode; credits without an end run to its end.
    val start = startMs?.toLong() ?: 0L
    val end = endMs?.toLong() ?: lengthMs
    return PlaybackMarker(startMs = start, endMs = end, kind = kind).takeIf { end > start }
}

@Serializable
private data class SegmentsResponse(
    val intro: Segment? = null,
    val recap: Segment? = null,
    val outro: Segment? = null,
)

// Milliseconds, which IntroDB gives with a fraction where a submission was timed finer.
@Serializable
private data class Segment(
    @SerialName("start_ms") val startMs: Double? = null,
    @SerialName("end_ms") val endMs: Double? = null,
)

private val json = Json { ignoreUnknownKeys = true }
