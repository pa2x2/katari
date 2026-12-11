package app.katari.subtitlesearch.api.search

import app.katari.language.api.tag.LanguageTag

/**
 * What to find subtitles for, in [languages].
 *
 * @property machineTranslated whether results a machine translated show; AI-translated ones always do, marked.
 */
data class SubtitleSearchQuery(
    val target: SubtitleTarget,
    val languages: List<LanguageTag>,
    val machineTranslated: Boolean,
)

/** The series episode or film subtitles are searched for. */
sealed interface SubtitleTarget {
    /**
     * A series or film matched by its ids, at least one of which is set. [tmdbId] is TMDB's TV id for a series and
     * its movie id for a film.
     */
    data class Matched(
        val imdbId: String?,
        val tmdbId: Long?,
        val episode: SubtitleEpisode?,
    ) : SubtitleTarget {
        init {
            require(imdbId != null || tmdbId != null) { "A matched series or film needs an id" }
        }
    }

    /** A title no series or film was matched to, searched by its name; [episode] is null when it has no number. */
    data class Titled(val title: String, val episode: Int?) : SubtitleTarget
}

/** An episode of a matched series; [season] is null for one numbered through the whole series. */
data class SubtitleEpisode(val season: Int?, val number: Int)
