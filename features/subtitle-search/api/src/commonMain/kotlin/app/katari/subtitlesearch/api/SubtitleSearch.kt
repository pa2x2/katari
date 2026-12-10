package app.katari.subtitlesearch.api

import app.katari.language.api.tag.LanguageTag
import app.katari.subtitlesearch.api.download.SubtitleDownloadResult
import app.katari.subtitlesearch.api.preference.SubtitleSearchPreferences
import app.katari.subtitlesearch.api.search.FoundSubtitle
import app.katari.subtitlesearch.api.search.SubtitleSearchQuery
import app.katari.subtitlesearch.api.search.SubtitleSearchResult
import app.katari.subtitlesearch.api.service.SubtitleService
import kotlinx.coroutines.flow.Flow

/** Finds subtitles online with the services this build has, for the player and its settings. */
interface SubtitleSearch {
    /** Every service, in the order Settings lists them. */
    val services: List<SubtitleService>

    val preferences: SubtitleSearchPreferences

    /** The services the profile searches with; none while finding subtitles online is off. */
    val searchedServices: Flow<List<SubtitleService>>

    /**
     * The languages the profile searches in: the ones it picked, or before it picked any, the app's language as the
     * services name it.
     */
    val languages: Flow<List<LanguageTag>>

    /** Every language a service keeps subtitles in. */
    val offeredLanguages: List<LanguageTag>

    /**
     * Keeps [picked] as the profile's languages: those of [languages] it still has in their order, the new ones after
     * them.
     */
    suspend fun setLanguages(picked: Set<LanguageTag>)

    /** Asks each searched service at once; a service that fails leaves the others' results. */
    suspend fun search(query: SubtitleSearchQuery): List<SubtitleSearchResult>

    suspend fun download(subtitle: FoundSubtitle): SubtitleDownloadResult

    /** Asks the searched services how many downloads are left today. */
    suspend fun refreshDownloads()
}
