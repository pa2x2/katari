package app.katari.entry.interactions.anime.introtimes.theintrodb

import app.katari.entry.interactions.anime.introtimes.IntroTimesAsked
import app.katari.entry.interactions.anime.introtimes.IntroTimesResult
import app.katari.entry.interactions.anime.mediamatch.MediaEpisode
import app.katari.entry.interactions.anime.mediamatch.MediaMatchEpisode
import app.katari.entry.interactions.anime.mediamatch.MediaMatchLookup
import app.katari.entry.interactions.anime.mediamatch.MediaMatchResult
import app.katari.entry.interactions.anime.mediamatch.episodeAsks
import app.katari.entry.interactions.anime.mediamatch.season
import app.katari.entry.interactions.anime.online.OnlineAnswer
import app.katari.entry.interactions.anime.online.answerOr
import app.katari.entry.interactions.anime.online.answerOrNull
import app.katari.entry.interactions.anime.online.askOnline
import app.katari.entry.interactions.anime.online.failure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import tachiyomi.domain.entry.model.MatchedMedia

/**
 * Finds intro and credits times in the databases kept by series and film ids, TheIntroDB and IntroDB, for episodes
 * whose source marks none: a database is asked by the ids of the series or film [matches] matched the episode's scope
 * to, for the episode that match places it at.
 */
@Inject
@SingleIn(AppScope::class)
internal class MediaTimesLookup(private val matches: MediaMatchLookup) {
    // The databases' answers for this run of the app, as AniSkip's are kept.
    private val answers = object : LinkedHashMap<AnswerKey, List<PlaybackMarker>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<AnswerKey, List<PlaybackMarker>>) =
            size > MAX_ANSWERS
    }

    /** [source]'s times for [episode]; [lengthMs] is its playing length, which TheIntroDB picks the release by. */
    suspend fun find(
        episode: MediaMatchEpisode,
        lengthMs: Long,
        source: MediaTimesSource,
    ): IntroTimesResult<MatchedMedia> {
        val media = when (val found = matches.match(episode.scope)) {
            is MediaMatchResult.Found -> found.media
            MediaMatchResult.NotFound -> return IntroTimesResult.NoMatch(episode.scope.title)
            MediaMatchResult.TurnedOff -> return IntroTimesResult.TurnedOff
            is MediaMatchResult.Failed -> return IntroTimesResult.Failed(found.failure)
        }
        val placement = media.placement ?: return IntroTimesResult.Found(
            media,
            null,
            times(media, null, lengthMs, source).answerOr { return IntroTimesResult.Failed(it) },
        )
        val number = episode.number ?: return IntroTimesResult.Unnumbered(media)
        // Without TVmaze's list the episode is asked for as the placement numbers it.
        val asks = episodeAsks(placement, number, matches.aired(media.tvdbId, media.imdbId).orEmpty())
        val first = asks.firstOrNull() ?: return IntroTimesResult.NoSuchEpisode(
            media,
            IntroTimesAsked(placement.season, placement.firstEpisode + number - 1),
        )
        val markers = times(media, asks, lengthMs, source).answerOr { return IntroTimesResult.Failed(it) }
        return IntroTimesResult.Found(media, first.asked, markers)
    }

    /** The first times [source] has under one of [asks], the ways to ask for one episode of [media]. */
    suspend fun times(
        media: MatchedMedia,
        asks: List<MediaEpisode>,
        lengthMs: Long,
        source: MediaTimesSource,
    ): OnlineAnswer<List<PlaybackMarker>> {
        asks.forEach { ask ->
            val answer = times(media, ask, lengthMs, source)
            if (answer.answerOrNull()?.isEmpty() != true) return answer
        }
        return OnlineAnswer.Answered(emptyList())
    }

    /**
     * [source]'s times for [episode] of [media], or for the film when null, on a cut [lengthMs] long; empty when it has
     * none.
     */
    suspend fun times(
        media: MatchedMedia,
        episode: MediaEpisode?,
        lengthMs: Long,
        source: MediaTimesSource,
    ): OnlineAnswer<List<PlaybackMarker>> {
        val key = AnswerKey(source.name, media.tvdbId, media.tmdbId, media.imdbId, episode, lengthMs / MS_PER_SECOND)
        synchronized(answers) { answers[key] }?.let { return OnlineAnswer.Answered(it) }
        return askOnline(source.name) { source.fetch(media, episode, lengthMs) }
            .also { answer -> answer.answerOrNull()?.let { synchronized(answers) { answers[key] = it } } }
    }

    private data class AnswerKey(
        val source: String,
        val tvdbId: Long?,
        val tmdbId: Long?,
        val imdbId: String?,
        val episode: MediaEpisode?,
        val lengthSeconds: Long,
    )

    private companion object {
        const val MAX_ANSWERS = 200
        const val MS_PER_SECOND = 1000L
    }
}

/** The episode as the settings name it: a running number has no season. */
internal val MediaEpisode.asked: IntroTimesAsked
    get() = when (this) {
        is MediaEpisode.InSeason -> IntroTimesAsked(season, episode)
        is MediaEpisode.Running -> IntroTimesAsked(season = null, episode = number)
    }
