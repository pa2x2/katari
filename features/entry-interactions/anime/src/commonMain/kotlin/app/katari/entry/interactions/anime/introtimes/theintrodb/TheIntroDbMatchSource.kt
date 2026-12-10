package app.katari.entry.interactions.anime.introtimes.theintrodb

import app.katari.entry.interactions.anime.introtimes.IntroTimesMatchChoice
import app.katari.entry.interactions.anime.introtimes.IntroTimesMatchEpisode
import app.katari.entry.interactions.anime.introtimes.IntroTimesMatchPick
import app.katari.entry.interactions.anime.introtimes.IntroTimesMatchSeason
import app.katari.entry.interactions.anime.introtimes.IntroTimesMatchSource
import app.katari.entry.interactions.anime.mediamatch.AiredEpisode
import app.katari.entry.interactions.anime.mediamatch.MediaCandidate
import app.katari.entry.interactions.anime.mediamatch.MediaMatchEpisode
import app.katari.entry.interactions.anime.mediamatch.MediaMatchLookup
import app.katari.entry.interactions.anime.mediamatch.airedIndex
import app.katari.entry.interactions.anime.mediamatch.episodeAsks
import app.katari.entry.interactions.anime.mediamatch.guessPlacement
import app.katari.entry.interactions.anime.mediamatch.numbersSeasonsByYear
import app.katari.entry.interactions.anime.mediamatch.placementAt
import app.katari.entry.interactions.anime.mediamatch.season
import app.katari.entry.interactions.anime.online.answerOrNull
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import tachiyomi.domain.entry.model.MatchedMedia
import tachiyomi.domain.entry.model.MediaPlacement

/**
 * The match TheIntroDB and IntroDB share, picked by hand: Wikidata's and TVmaze's series and films, a series opened
 * into the episodes TVmaze lists for it so the playing one can be pointed at, with [source]'s times for it.
 */
internal class TheIntroDbMatchSource(
    private val matches: MediaMatchLookup,
    private val times: MediaTimesLookup,
    private val source: MediaTimesSource,
) : IntroTimesMatchSource<MediaCandidate, MatchedMedia> {

    override suspend fun search(query: String): List<MediaCandidate> = matches.search(query)

    override suspend fun openMatch(match: MatchedMedia, episode: MediaMatchEpisode): TheIntroDbMatchChoice? {
        if (match.placement == null) return film(match)
        val aired = matches.aired(match.tvdbId, match.imdbId) ?: return null
        return TheIntroDbMatchChoice(times, source, match, film = false, aired, episode.number ?: PLAYING_FIRST)
    }

    override suspend fun openCandidate(
        candidate: MediaCandidate,
        episode: MediaMatchEpisode,
    ): TheIntroDbMatchChoice? {
        if (candidate.film) return film(candidate.toMedia(null))
        val aired = matches.aired(candidate.tvdbId, candidate.imdbId) ?: return null
        // Where the scope's episodes can't be placed, the series opens with none pointed at.
        val media = candidate.toMedia(guessPlacement(episode.scope, aired))
        return TheIntroDbMatchChoice(times, source, media, film = false, aired, episode.number ?: PLAYING_FIRST)
    }

    private fun film(media: MatchedMedia) =
        TheIntroDbMatchChoice(times, source, media, film = true, aired = emptyList(), number = PLAYING_FIRST)

    private companion object {
        // An episode without a number of its own is placed as the scope's first.
        const val PLAYING_FIRST = 1
    }
}

/**
 * [media] opened among [aired], TVmaze's list of it, which is empty for a film and for a series TVmaze doesn't list.
 * [number] is the playing episode's place in its scope. A series whose seasons TVmaze numbers by year is one run of
 * episodes numbered through, as TheIntroDB is asked for it. Its times are [source]'s.
 */
internal class TheIntroDbMatchChoice(
    private val times: MediaTimesLookup,
    private val source: MediaTimesSource,
    private val media: MatchedMedia,
    override val film: Boolean,
    private val aired: List<AiredEpisode>,
    private val number: Int,
) : IntroTimesMatchChoice<MatchedMedia> {
    private val oneRun = aired.numbersSeasonsByYear

    override val title get() = media.title
    override val year get() = media.year

    override val seasons: List<IntroTimesMatchSeason> = when {
        oneRun -> listOf(
            IntroTimesMatchSeason(
                number = ONE_RUN_SEASON,
                title = null,
                year = null,
                episodes = aired.mapIndexed { index, episode ->
                    IntroTimesMatchEpisode(index + 1, episode.name, episode.aired)
                },
            ),
        )
        else -> aired.groupBy { it.season }.map { (season, episodes) ->
            IntroTimesMatchSeason(
                number = season,
                title = null,
                year = null,
                episodes = episodes.map { IntroTimesMatchEpisode(it.number, it.name, it.aired) },
            )
        }
    }

    override val located: IntroTimesMatchPick? = media.placement?.let { placement ->
        if (aired.isEmpty()) {
            val episode = placement.firstEpisode + number - 1
            return@let IntroTimesMatchPick(placement.season, episode).takeIf { episode >= 1 }
        }
        val index = airedIndex(placement, number, aired) ?: return@let null
        val episode = aired.getOrNull(index) ?: return@let null
        when {
            oneRun -> IntroTimesMatchPick(ONE_RUN_SEASON, index + 1)
            else -> IntroTimesMatchPick(episode.season, episode.number)
        }
    }

    override suspend fun times(pick: IntroTimesMatchPick?, lengthMs: Long): List<PlaybackMarker>? {
        if (film) return times.times(media, null, lengthMs, source).answerOrNull()
        val placement = pick?.let { placement(it, playing = 1) } ?: return emptyList()
        return times.times(media, episodeAsks(placement, 1, aired), lengthMs, source).answerOrNull()
    }

    override fun match(pick: IntroTimesMatchPick?): MatchedMedia {
        val placement = pick?.takeIf { it != located }?.let { placement(it, number) } ?: return media
        return media.copy(placement = placement)
    }

    /** Where a scope starts whose [playing]-th episode is [pick]; null when [pick] isn't an episode of the series. */
    private fun placement(pick: IntroTimesMatchPick, playing: Int): MediaPlacement? {
        if (aired.isEmpty()) return MediaPlacement(pick.season, pick.episode - (playing - 1))
        val index = when {
            oneRun -> pick.episode - 1
            else -> aired.indexOfFirst { it.season == pick.season && it.number == pick.episode }
        }
        return if (index in aired.indices) placementAt(index, playing, aired) else null
    }

    private companion object {
        const val ONE_RUN_SEASON = 1
    }
}
