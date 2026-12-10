package app.katari.entry.interactions.anime.introtimes.theintrodb

import app.katari.entry.interactions.anime.mediamatch.MediaEpisode
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import tachiyomi.domain.entry.model.MatchedMedia

/**
 * A database of intro and credits times that series and films are asked for by the ids their match keeps, such as
 * TheIntroDB or IntroDB.
 */
internal interface MediaTimesSource {
    /** The database's own name, which the log and the reason it gave no answer show. */
    val name: String

    /**
     * The times for [episode] of the series [media], or for the film when [episode] is null, on a cut [lengthMs] long;
     * empty when it has none.
     */
    suspend fun fetch(media: MatchedMedia, episode: MediaEpisode?, lengthMs: Long): List<PlaybackMarker>
}
