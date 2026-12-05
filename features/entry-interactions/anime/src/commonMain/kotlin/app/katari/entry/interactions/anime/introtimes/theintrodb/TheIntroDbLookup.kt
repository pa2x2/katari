package app.katari.entry.interactions.anime.introtimes.theintrodb

import app.katari.entry.interactions.anime.introtimes.IntroTimesAsked
import app.katari.entry.interactions.anime.introtimes.IntroTimesEpisode
import app.katari.entry.interactions.anime.introtimes.IntroTimesFailure
import app.katari.entry.interactions.anime.introtimes.IntroTimesResult
import app.katari.entry.interactions.anime.introtimes.IntroTimesScope
import app.katari.entry.interactions.anime.introtimes.OnlineAnswer
import app.katari.entry.interactions.anime.introtimes.answerOr
import app.katari.entry.interactions.anime.introtimes.answerOrNull
import app.katari.entry.interactions.anime.introtimes.askOnline
import app.katari.entry.interactions.anime.introtimes.failure
import app.katari.entry.interactions.anime.introtimes.titleSeason
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.source.entry.PlaybackMarker
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import tachiyomi.domain.entry.model.TheIntroDbMatch
import tachiyomi.domain.entry.model.TheIntroDbMedia
import tachiyomi.domain.entry.model.TheIntroDbPlacement
import tachiyomi.domain.entry.repository.TheIntroDbMatchRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.days

/**
 * Finds intro and credits times in the databases kept by series and film ids, TheIntroDB and IntroDB, for episodes
 * whose source marks none, on one match they share: the episode's scope is matched once to a series or film found by
 * title on Wikidata, or on TVmaze when Wikidata has none, and kept with where its episodes sit in the series. A
 * database is then asked by that series' or film's ids, for the episode TVmaze's list of the series puts the scope's
 * at, so one numbered past a season's end is found in the next.
 */
@Inject
@SingleIn(AppScope::class)
internal class TheIntroDbLookup(
    private val matchRepository: TheIntroDbMatchRepository,
    private val wikidata: WikidataMediaSearch,
    private val tvMaze: TvMazeShows,
) {
    // The databases' answers for this run of the app, as AniSkip's are kept.
    private val answers = object : LinkedHashMap<AnswerKey, List<PlaybackMarker>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<AnswerKey, List<PlaybackMarker>>) =
            size > MAX_ANSWERS
    }

    // TheIntroDB's and IntroDB's lookups of one episode start together; the second waits for the first's match and
    // TVmaze list instead of searching and asking again.
    private val matching = Mutex()
    private val airing = Mutex()

    // TVmaze's lists for this run, so stepping through a series' episodes asks for its list once.
    private val airedLists = object : LinkedHashMap<MediaKey, List<AiredEpisode>>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<MediaKey, List<AiredEpisode>>) =
            size > MAX_AIRED_LISTS
    }

    /** [source]'s times for [episode]; [lengthMs] is its playing length, which TheIntroDB picks the release by. */
    suspend fun find(
        episode: IntroTimesEpisode,
        lengthMs: Long,
        source: MediaTimesSource,
    ): IntroTimesResult<TheIntroDbMedia> {
        val media = when (val found = media(episode.scope)) {
            is MediaLookup.Found -> found.media
            MediaLookup.NotFound -> return IntroTimesResult.NoMatch(episode.scope.title)
            MediaLookup.TurnedOff -> return IntroTimesResult.TurnedOff
            is MediaLookup.Failed -> return IntroTimesResult.Failed(found.failure)
        }
        val placement = media.placement ?: return IntroTimesResult.Found(
            media,
            null,
            times(media, null, lengthMs, source).answerOr { return IntroTimesResult.Failed(it) },
        )
        val number = episode.number ?: return IntroTimesResult.Unnumbered(media)
        // Without TVmaze's list the episode is asked for as the placement numbers it.
        val asks = episodeAsks(placement, number, aired(media.tvdbId, media.imdbId).orEmpty())
        val first = asks.firstOrNull() ?: return IntroTimesResult.NoSuchEpisode(
            media,
            IntroTimesAsked(placement.season, placement.firstEpisode + number - 1),
        )
        val markers = times(media, asks, lengthMs, source).answerOr { return IntroTimesResult.Failed(it) }
        return IntroTimesResult.Found(media, first.asked, markers)
    }

    /** The first times [source] has under one of [asks], the ways to ask for one episode of [media]. */
    suspend fun times(
        media: TheIntroDbMedia,
        asks: List<TheIntroDbEpisode>,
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
        media: TheIntroDbMedia,
        episode: TheIntroDbEpisode?,
        lengthMs: Long,
        source: MediaTimesSource,
    ): OnlineAnswer<List<PlaybackMarker>> {
        val key = AnswerKey(source.name, media.tvdbId, media.tmdbId, media.imdbId, episode, lengthMs / MS_PER_SECOND)
        synchronized(answers) { answers[key] }?.let { return OnlineAnswer.Answered(it) }
        return askOnline(source.name) { source.fetch(media, episode, lengthMs) }
            .also { answer -> answer.answerOrNull()?.let { synchronized(answers) { answers[key] = it } } }
    }

    /**
     * Wikidata's and TVmaze's series and films by [query], Wikidata's first and one both know listed once. Either
     * fills the list alone; it fails only when neither answers. A series Wikidata lists without a cover takes TVmaze's.
     */
    suspend fun search(query: String): List<TheIntroDbCandidate> = coroutineScope {
        val fromWikidata = async { answer { wikidata.search(query) } }
        val fromTvMaze = async { answer { tvMaze.search(query) } }
        val answered = listOf(fromWikidata.await(), fromTvMaze.await())
        if (answered.all { it.isFailure }) {
            val _ = answered.first().getOrThrow()
        }
        val found = mutableListOf<TheIntroDbCandidate>()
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
    suspend fun pick(scope: IntroTimesScope, media: TheIntroDbMedia?) {
        matchRepository.upsert(
            TheIntroDbMatch(
                entryId = scope.entryId,
                groupKey = scope.groupKey,
                media = media,
                pickedByUser = true,
                checkedAt = System.currentTimeMillis(),
            ),
        )
    }

    private suspend fun media(scope: IntroTimesScope): MediaLookup = matching.withLock {
        val stored = matchRepository.get(scope.entryId, scope.groupKey)
        stored?.media?.let { return@withLock MediaLookup.Found(it) }
        if (stored?.pickedByUser == true) return@withLock MediaLookup.TurnedOff
        val now = System.currentTimeMillis()
        // A series Wikidata and TVmaze didn't have may be added later, so it is searched for again after a while.
        if (stored != null && now - stored.checkedAt < SEARCH_AGAIN_AFTER_MS) return@withLock MediaLookup.NotFound
        // The whole title first; one that names a season is then looked for as the series, which both keep whole.
        val titles = listOfNotNull(scope.title, titleSeason(scope.title)?.series)
        var failure: IntroTimesFailure? = null
        val candidate = titles.firstNotNullOfOrNull { title ->
            val fromWikidata = askOnline("Wikidata") { wikidata.search(title) }
            fromWikidata.answerOrNull()?.let { bestMedia(it, scope, title) } ?: run {
                val fromTvMaze = askOnline("TVmaze") { tvMaze.search(title) }
                failure = failure ?: fromWikidata.failure ?: fromTvMaze.failure
                fromTvMaze.answerOrNull()?.let { bestMedia(it, scope, title) }
            }
        }
        // Nothing found while a service was down isn't kept, so the next episode searches again.
        if (candidate == null) failure?.let { return@withLock MediaLookup.Failed(it) }
        val media = candidate?.let { found ->
            if (found.film) return@let found.toMedia(placement = null)
            // A series whose episodes can't be placed isn't kept: the wrong episode's times are worse than none.
            placement(scope, found)?.let { found.toMedia(placement = it) }
        }
        matchRepository.upsert(
            TheIntroDbMatch(
                entryId = scope.entryId,
                groupKey = scope.groupKey,
                media = media,
                pickedByUser = false,
                checkedAt = now,
            ),
        )
        media?.let(MediaLookup::Found) ?: MediaLookup.NotFound
    }

    private suspend fun placement(scope: IntroTimesScope, series: TheIntroDbCandidate): TheIntroDbPlacement? =
        guessPlacement(scope, aired(series.tvdbId, series.imdbId).orEmpty())

    private sealed interface MediaLookup {
        data class Found(val media: TheIntroDbMedia) : MediaLookup
        data object NotFound : MediaLookup
        data object TurnedOff : MediaLookup
        data class Failed(val failure: IntroTimesFailure) : MediaLookup
    }

    private data class AnswerKey(
        val source: String,
        val tvdbId: Long?,
        val tmdbId: Long?,
        val imdbId: String?,
        val episode: TheIntroDbEpisode?,
        val lengthSeconds: Long,
    )

    private data class MediaKey(val tvdbId: Long?, val imdbId: String?)

    private companion object {
        const val MAX_ANSWERS = 200
        const val MAX_AIRED_LISTS = 20
        const val MS_PER_SECOND = 1000L
        val SEARCH_AGAIN_AFTER_MS = 7.days.inWholeMilliseconds
    }
}

/** The episode as the settings name it: a running number has no season. */
internal val TheIntroDbEpisode.asked: IntroTimesAsked
    get() = when (this) {
        is TheIntroDbEpisode.InSeason -> IntroTimesAsked(season, episode)
        is TheIntroDbEpisode.Running -> IntroTimesAsked(season = null, episode = number)
    }

private inline fun <T> answer(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    Result.failure(e)
}
