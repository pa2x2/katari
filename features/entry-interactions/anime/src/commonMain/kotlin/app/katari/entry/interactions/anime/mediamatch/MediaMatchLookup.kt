package app.katari.entry.interactions.anime.mediamatch

import app.katari.entry.interactions.anime.online.OnlineFailure
import app.katari.entry.interactions.anime.online.answerOrNull
import app.katari.entry.interactions.anime.online.askOnline
import app.katari.entry.interactions.anime.online.failure
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.domain.entry.model.MatchedMedia
import tachiyomi.domain.entry.model.MediaMatch
import tachiyomi.domain.entry.model.MediaPlacement
import tachiyomi.domain.entry.repository.MediaMatchRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.days

/**
 * Matches a scope's episodes to the series or film services keep by ids, for intro times from TheIntroDB and IntroDB
 * and for subtitles found online alike: the scope is matched once to a series or film found by title on Wikidata, or
 * on TVmaze when Wikidata has none, and kept with where its episodes sit in the series, so a service is asked for the
 * episode TVmaze's list of the series puts the scope's at and one numbered past a season's end is found in the next.
 */
@Inject
@SingleIn(AppScope::class)
internal class MediaMatchLookup(
    private val matchRepository: MediaMatchRepository,
    private val wikidata: WikidataMediaSearch,
    private val tvMaze: TvMazeShows,
) {
    // Lookups of one episode for several services start together; the later ones wait for the first's match and
    // TVmaze list instead of searching and asking again.
    private val matching = Mutex()
    private val airing = Mutex()

    // TVmaze's lists for this run, so stepping through a series' episodes asks for its list once.
    private val airedLists = object : LinkedHashMap<MediaKey, List<AiredEpisode>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MediaKey, List<AiredEpisode>>) =
            size > MAX_AIRED_LISTS
    }

    /**
     * Wikidata's and TVmaze's series and films by [query], Wikidata's first and one both know listed once. Either
     * fills the list alone; it fails only when neither answers. A series Wikidata lists without a cover takes TVmaze's.
     */
    suspend fun search(query: String): List<MediaCandidate> = coroutineScope {
        val fromWikidata = async { answer { wikidata.search(query) } }
        val fromTvMaze = async { answer { tvMaze.search(query) } }
        val answered = listOf(fromWikidata.await(), fromTvMaze.await())
        if (answered.all { it.isFailure }) {
            val _ = answered.first().getOrThrow()
        }
        val found = mutableListOf<MediaCandidate>()
        answered.mapNotNull { it.getOrNull() }.flatten().forEach { candidate ->
            val same = found.indexOfFirst(candidate::isSameAs)
            when {
                same < 0 -> found += candidate
                found[same].coverUrl == null -> found[same] = found[same].copy(coverUrl = candidate.coverUrl)
            }
        }
        found.map { candidate ->
            async {
                if (candidate.film || candidate.coverUrl != null) return@async candidate
                candidate.copy(
                    coverUrl = askOnline("TVmaze") {
                        tvMaze.cover(candidate.tvdbId, candidate.imdbId)
                    }.answerOrNull(),
                )
            }
        }.awaitAll()
    }

    /**
     * The aired episodes of the series known by [tvdbId] or [imdbId], empty when TVmaze doesn't list it; null when
     * TVmaze couldn't be reached.
     */
    suspend fun aired(tvdbId: Long?, imdbId: String?): List<AiredEpisode>? = airing.withLock {
        val key = MediaKey(tvdbId, imdbId)
        synchronized(airedLists) { airedLists[key] }
            ?: askOnline("TVmaze") { tvMaze.episodes(tvdbId, imdbId) }.answerOrNull()
                ?.also { synchronized(airedLists) { airedLists[key] = it } }
    }

    /** Keeps [media] for [scope] in place of any found by title; null is None, which looks up nothing. */
    suspend fun pick(scope: MediaMatchScope, media: MatchedMedia?) {
        matchRepository.upsert(
            MediaMatch(
                entryId = scope.entryId,
                groupKey = scope.groupKey,
                media = media,
                pickedByUser = true,
                checkedAt = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun match(scope: MediaMatchScope): MediaMatchResult = matching.withLock {
        val stored = matchRepository.get(scope.entryId, scope.groupKey)
        stored?.media?.let { return@withLock MediaMatchResult.Found(it) }
        if (stored?.pickedByUser == true) return@withLock MediaMatchResult.TurnedOff
        val now = System.currentTimeMillis()
        // A series Wikidata and TVmaze didn't have may be added later, so it is searched for again after a while.
        if (stored != null && now - stored.checkedAt < SEARCH_AGAIN_AFTER_MS) return@withLock MediaMatchResult.NotFound
        // The whole title first; one that names a season is then looked for as the series, which both keep whole.
        val titles = listOfNotNull(scope.title, titleSeason(scope.title)?.series)
        var failure: OnlineFailure? = null
        val candidate = titles.firstNotNullOfOrNull { title ->
            val fromWikidata = askOnline("Wikidata") { wikidata.search(title) }
            fromWikidata.answerOrNull()?.let { bestMedia(it, scope, title) } ?: run {
                val fromTvMaze = askOnline("TVmaze") { tvMaze.search(title) }
                failure = failure ?: fromWikidata.failure ?: fromTvMaze.failure
                fromTvMaze.answerOrNull()?.let { bestMedia(it, scope, title) }
            }
        }
        // Nothing found while a service was down isn't kept, so the next episode searches again.
        if (candidate == null) failure?.let { return@withLock MediaMatchResult.Failed(it) }
        val media = candidate?.let { found ->
            if (found.film) return@let found.toMedia(placement = null)
            // A series whose episodes can't be placed isn't kept: the wrong episode's times are worse than none.
            placement(scope, found)?.let { found.toMedia(placement = it) }
        }
        matchRepository.upsert(
            MediaMatch(
                entryId = scope.entryId,
                groupKey = scope.groupKey,
                media = media,
                pickedByUser = false,
                checkedAt = now,
            ),
        )
        media?.let(MediaMatchResult::Found) ?: MediaMatchResult.NotFound
    }

    private suspend fun placement(scope: MediaMatchScope, series: MediaCandidate): MediaPlacement? =
        guessPlacement(scope, aired(series.tvdbId, series.imdbId).orEmpty())

    private data class MediaKey(val tvdbId: Long?, val imdbId: String?)

    private companion object {
        const val MAX_AIRED_LISTS = 20
        val SEARCH_AGAIN_AFTER_MS = 7.days.inWholeMilliseconds
    }
}

/** What matching a scope came to. */
internal sealed interface MediaMatchResult {
    data class Found(val media: MatchedMedia) : MediaMatchResult
    data object NotFound : MediaMatchResult

    /** The viewer picked None for the scope. */
    data object TurnedOff : MediaMatchResult
    data class Failed(val failure: OnlineFailure) : MediaMatchResult
}

private inline fun <T> answer(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
