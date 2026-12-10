package app.katari.subtitlesearch.spi

import app.katari.subtitlesearch.api.download.SubtitleDownloadResult
import app.katari.subtitlesearch.api.search.FoundSubtitle
import app.katari.subtitlesearch.api.search.SubtitleSearchQuery
import app.katari.subtitlesearch.api.search.SubtitleSearchResult
import app.katari.subtitlesearch.api.service.SubtitleService

/** A subtitle service as the runtime asks it, which decides when it is asked. */
interface SubtitleProvider : SubtitleService {
    /** Asks for subtitles in the [SubtitleSearchQuery.languages] the service keeps, none when it keeps none of them. */
    suspend fun search(query: SubtitleSearchQuery): SubtitleSearchResult

    /** Downloads [subtitle], one of this service's, counting against [SubtitleService.downloads]. */
    suspend fun download(subtitle: FoundSubtitle): SubtitleDownloadResult

    /** Asks the service how many downloads are left today, where it can tell before a download. */
    suspend fun refreshDownloads()
}

/** One provider's place among the others, which Settings and the search list in [order]. */
data class SubtitleProviderContribution(
    val provider: SubtitleProvider,
    val order: Int,
)
