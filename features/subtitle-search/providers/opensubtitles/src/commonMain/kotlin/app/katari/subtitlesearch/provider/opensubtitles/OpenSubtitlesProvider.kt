package app.katari.subtitlesearch.provider.opensubtitles

import app.katari.subtitlesearch.api.account.SubtitleAccount
import app.katari.subtitlesearch.api.download.SubtitleDownloadResult
import app.katari.subtitlesearch.api.search.FoundSubtitle
import app.katari.subtitlesearch.api.search.SubtitleSearchQuery
import app.katari.subtitlesearch.api.search.SubtitleSearchResult
import app.katari.subtitlesearch.api.search.SubtitleTarget
import app.katari.subtitlesearch.api.service.DailyDownloads
import app.katari.subtitlesearch.api.service.SubtitleServiceCredit
import app.katari.subtitlesearch.api.service.SubtitleServiceId
import app.katari.subtitlesearch.provider.opensubtitles.account.OpenSubtitlesAccount
import app.katari.subtitlesearch.provider.opensubtitles.protocol.OpenSubtitlesClient
import app.katari.subtitlesearch.provider.opensubtitles.protocol.OpenSubtitlesLanguages
import app.katari.subtitlesearch.provider.opensubtitles.protocol.OpenSubtitlesSession
import app.katari.subtitlesearch.provider.opensubtitles.protocol.SearchEntry
import app.katari.subtitlesearch.spi.SubtitleProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.HttpException
import kotlinx.coroutines.flow.StateFlow
import logcat.LogPriority
import logcat.asLog
import logcat.logcat
import tachiyomi.i18n.*
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant

@Inject
@SingleIn(AppScope::class)
internal class OpenSubtitlesProvider(
    private val client: OpenSubtitlesClient,
    override val account: OpenSubtitlesAccount,
) : SubtitleProvider {
    override val id = ID
    override val name = "OpenSubtitles"
    override val summary = MR.strings.subtitle_search_opensubtitles_summary
    override val credit = SubtitleServiceCredit(name = "OpenSubtitles.com", url = "https://www.opensubtitles.com")
    override val languages = OpenSubtitlesLanguages.tags
    override val downloads: StateFlow<DailyDownloads?> = account.downloads

    override suspend fun search(query: SubtitleSearchQuery): SubtitleSearchResult {
        val languages = query.languages.mapNotNull(OpenSubtitlesLanguages::code).distinct().sorted()
        if (languages.isEmpty()) return SubtitleSearchResult.Found(ID, emptyList())
        val parameters = buildMap {
            putAll(query.target.parameters())
            put("languages", languages.joinToString(","))
            if (query.machineTranslated) put("machine_translated", "include")
        }
        return try {
            val entries = mutableListOf<SearchEntry>()
            var page = 1
            do {
                val answer = signedIn { session -> client.search(parameters, page, session) }
                entries += answer.data
                page++
            } while (page <= answer.totalPages && page <= MAX_PAGES)
            SubtitleSearchResult.Found(ID, entries.mapNotNull(::found))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Couldn't search OpenSubtitles\n${e.asLog()}" }
            SubtitleSearchResult.Failed(ID, reached = e !is IOException)
        }
    }

    override suspend fun download(subtitle: FoundSubtitle): SubtitleDownloadResult = try {
        val answer = signedIn { session -> client.download(subtitle.fileId.toLong(), session) }
        val resetsAt = answer.resetTimeUtc?.let(::instantOrNull)
        val link = answer.link
        if (link == null) {
            account.counted(left = 0, perDay = null, resetsAt = resetsAt)
            SubtitleDownloadResult.LimitReached(resetsAt)
        } else {
            val content = client.fetch(link)
            answer.remaining?.let { left ->
                account.counted(left = left, perDay = answer.requests?.let { it + left }, resetsAt = resetsAt)
            }
            SubtitleDownloadResult.Downloaded(content, answer.fileName ?: "${subtitle.fileId}.srt")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        logcat(LogPriority.WARN) { "Couldn't download from OpenSubtitles\n${e.asLog()}" }
        SubtitleDownloadResult.Failed(reached = e !is IOException)
    }

    // Only an account's page tells what's left before a download; without one it is known after the first.
    override suspend fun refreshDownloads() {
        try {
            val info = signedIn { session -> session?.let { client.userInfo(it) } } ?: return
            account.counted(left = info.remainingDownloads, perDay = info.allowedDownloads, resetsAt = null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.WARN) { "Couldn't ask OpenSubtitles for the downloads left\n${e.asLog()}" }
        }
    }

    // A sign-in OpenSubtitles ended before its day was up is replaced once.
    private suspend fun <T> signedIn(call: suspend (OpenSubtitlesSession?) -> T): T {
        val session = account.session()
        return try {
            call(session)
        } catch (e: HttpException) {
            if (session == null || e.code != HTTP_UNAUTHORIZED) throw e
            account.lapsed(session)
            call(account.session())
        }
    }

    private fun found(entry: SearchEntry): FoundSubtitle? {
        val attributes = entry.attributes
        // A film split over several discs comes as several files, which a player can't show as one subtitle.
        val file = attributes.files.singleOrNull() ?: return null
        val language = attributes.language?.let(OpenSubtitlesLanguages::tag) ?: return null
        return FoundSubtitle(
            service = ID,
            fileId = file.fileId.toString(),
            release = attributes.release?.takeIf { it.isNotBlank() } ?: file.fileName.orEmpty(),
            language = language,
            downloads = attributes.downloadCount,
            hearingImpaired = attributes.hearingImpaired,
            aiTranslated = attributes.aiTranslated,
            machineTranslated = attributes.machineTranslated,
            trusted = attributes.fromTrusted,
            foreignPartsOnly = attributes.foreignPartsOnly,
        )
    }

    private companion object {
        val ID = SubtitleServiceId("opensubtitles")

        /** Each page holds 50; an episode rarely has more than 150 in the languages asked for. */
        const val MAX_PAGES = 3
        const val HTTP_UNAUTHORIZED = 401
    }
}

/**
 * The API's parameters for [this]: a series by its id with the episode's numbers, as its documentation recommends, a
 * film by its own id, and a title no series was matched to by name. A match is searched by one id, IMDb's before
 * TMDB's, so a service that maps the two differently can't narrow it to nothing.
 */
private fun SubtitleTarget.parameters(): Map<String, String> = when (this) {
    is SubtitleTarget.Matched -> buildMap {
        val prefix = if (episode != null) "parent_" else ""
        val id = imdbId?.let(::imdbNumber)?.let { "imdb_id" to it } ?: tmdbId?.let { "tmdb_id" to it.toString() }
        id?.let { (name, value) -> put("$prefix$name", value) }
        episode?.season?.let { put("season_number", it.toString()) }
        episode?.let { put("episode_number", it.number.toString()) }
    }
    is SubtitleTarget.Titled -> buildMap {
        put("query", title)
        episode?.let { put("episode_number", it.toString()) }
    }
}

/** The API takes IMDb's ids as numbers without leading zeros: 22248376 for "tt22248376". */
private fun imdbNumber(imdbId: String): String? = imdbId.removePrefix("tt").toLongOrNull()?.toString()

private fun instantOrNull(text: String): Instant? = try {
    Instant.parse(text)
} catch (_: IllegalArgumentException) {
    null
}
