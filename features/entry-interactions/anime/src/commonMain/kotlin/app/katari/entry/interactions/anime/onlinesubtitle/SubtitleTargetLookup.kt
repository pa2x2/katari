package app.katari.entry.interactions.anime.onlinesubtitle

import app.katari.entry.interactions.anime.mediamatch.MediaEpisode
import app.katari.entry.interactions.anime.mediamatch.MediaMatchEpisode
import app.katari.entry.interactions.anime.mediamatch.MediaMatchLookup
import app.katari.entry.interactions.anime.mediamatch.MediaMatchResult
import app.katari.entry.interactions.anime.mediamatch.episodeAsks
import app.katari.subtitlesearch.api.search.SubtitleEpisode
import app.katari.subtitlesearch.api.search.SubtitleTarget
import dev.zacsweers.metro.Inject

/** What subtitles for an episode are searched for, and the series match it came from. */
internal data class SubtitleTargetMatch(val match: MediaMatchResult, val target: SubtitleTarget)

/**
 * Finds what to search subtitles for by the series match intro times from TheIntroDB and IntroDB use: the matched
 * series' ids with the episode TVmaze's list of it puts the playing one at, or the film's; the title when nothing is
 * matched, or the matched series when the episode has no number to count by.
 */
@Inject
internal class SubtitleTargetLookup(private val matches: MediaMatchLookup) {
    suspend fun target(episode: MediaMatchEpisode): SubtitleTargetMatch {
        val match = matches.match(episode.scope)
        val media = (match as? MediaMatchResult.Found)?.media
        val titled = SubtitleTarget.Titled(episode.scope.title, episode.number)
        if (media == null || (media.imdbId == null && media.tmdbId == null)) return SubtitleTargetMatch(match, titled)
        val placement = media.placement
            ?: return SubtitleTargetMatch(match, SubtitleTarget.Matched(media.imdbId, media.tmdbId, episode = null))
        val number = episode.number
            ?: return SubtitleTargetMatch(match, SubtitleTarget.Titled(media.title, episode = null))
        // Without TVmaze's list the episode is counted on within the placement's season.
        val aired = matches.aired(media.tvdbId, media.imdbId).orEmpty()
        val asked = when (val ask = episodeAsks(placement, number, aired).firstOrNull()) {
            is MediaEpisode.InSeason -> SubtitleEpisode(ask.season, ask.episode)
            is MediaEpisode.Running -> SubtitleEpisode(season = null, number = ask.number)
            // The series has no such episode, so the match is off for this one.
            null -> return SubtitleTargetMatch(match, titled)
        }
        return SubtitleTargetMatch(match, SubtitleTarget.Matched(media.imdbId, media.tmdbId, asked))
    }
}
