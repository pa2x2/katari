package app.katari.subtitlesearch.api.search

import app.katari.subtitlesearch.api.service.SubtitleServiceId

/** What one service answered a search with. */
sealed interface SubtitleSearchResult {
    val service: SubtitleServiceId

    data class Found(override val service: SubtitleServiceId, val subtitles: List<FoundSubtitle>) :
        SubtitleSearchResult

    /** [reached] is false when the service couldn't be connected to, true when it answered with an error. */
    data class Failed(override val service: SubtitleServiceId, val reached: Boolean) : SubtitleSearchResult
}
