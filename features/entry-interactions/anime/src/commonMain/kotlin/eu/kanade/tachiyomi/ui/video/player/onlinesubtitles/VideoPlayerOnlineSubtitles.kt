package eu.kanade.tachiyomi.ui.video.player.onlinesubtitles

import app.katari.entry.interactions.anime.addedsubtitle.AddedSubtitleTrack
import app.katari.entry.interactions.anime.addedsubtitle.AddedSubtitles
import app.katari.entry.interactions.anime.mediamatch.MediaMatchEpisode
import app.katari.entry.interactions.anime.mediamatch.MediaMatchEpisodeReader
import app.katari.entry.interactions.anime.onlinesubtitle.SubtitleTargetLookup
import app.katari.entry.interactions.anime.onlinesubtitle.SubtitleTargetMatch
import app.katari.entry.interactions.anime.stream.addedSubtitleKey
import app.katari.language.api.tag.LanguageTag
import app.katari.subtitlesearch.api.SubtitleSearch
import app.katari.subtitlesearch.api.download.SubtitleDownloadResult
import app.katari.subtitlesearch.api.search.FoundSubtitle
import app.katari.subtitlesearch.api.search.SubtitleSearchQuery
import app.katari.subtitlesearch.api.search.SubtitleSearchResult
import app.katari.subtitlesearch.api.search.SubtitleTarget
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat

/** Where the search for the playing episode stands. */
internal sealed interface VideoPlayerSubtitleResults {
    /** Nothing is searched for yet: the episode's series match is still being found. */
    data object Matching : VideoPlayerSubtitleResults
    data object Searching : VideoPlayerSubtitleResults

    /** Each searched service's answer. */
    data class Answered(val results: List<SubtitleSearchResult>) : VideoPlayerSubtitleResults
}

/** A picked result that isn't added yet. */
internal sealed interface VideoPlayerSubtitlePick {
    data object Downloading : VideoPlayerSubtitlePick

    /** [reached] is false when the service couldn't be connected to. */
    data class Failed(val reached: Boolean) : VideoPlayerSubtitlePick
}

/**
 * The online subtitle search of the episode [chapterId].
 *
 * @property episode null until the episode is read, and when it can't be.
 * @property matched what the search is for and the series match it came from; null while that is found.
 * @property languages the languages the profile searches in, in the order the results list them, and [leftOut] those
 *   the viewer left out of this search.
 * @property picks the results picked and not added yet, by their added subtitle's key.
 */
internal data class VideoPlayerOnlineSubtitlesState(
    val chapterId: Long,
    val episode: MediaMatchEpisode?,
    val matched: SubtitleTargetMatch?,
    val languages: List<LanguageTag>,
    val leftOut: Set<LanguageTag>,
    val results: VideoPlayerSubtitleResults,
    val added: List<AddedSubtitleTrack>,
    val picks: Map<String, VideoPlayerSubtitlePick>,
    val attempt: Int,
) {
    val searchedLanguages: List<LanguageTag> get() = languages - leftOut

    fun addedFor(found: FoundSubtitle): AddedSubtitleTrack? =
        added.firstOrNull { it.subtitle.key == found.addedKey }
}

/** The key the subtitle has once it is added. */
internal val FoundSubtitle.addedKey: String get() = addedSubtitleKey(service.value, fileId)

/**
 * The player's page that finds subtitles for the playing episode online and adds the picked one to it. It searches
 * for what the episode's series match points at, in the profile's languages, again whenever either changes, and
 * keeps its results while the same episode plays. [onAdded] shows the episode's added subtitles with the picked one
 * playing.
 */
internal class VideoPlayerOnlineSubtitles(
    private val scope: CoroutineScope,
    private val search: SubtitleSearch,
    private val episodes: MediaMatchEpisodeReader,
    private val targets: SubtitleTargetLookup,
    private val addedSubtitles: AddedSubtitles,
    private val onAdded: (chapterId: Long, added: List<AddedSubtitleTrack>, picked: VideoSubtitle) -> Unit,
) {
    private val mutableState = MutableStateFlow<VideoPlayerOnlineSubtitlesState?>(null)
    val state: StateFlow<VideoPlayerOnlineSubtitlesState?> = mutableState.asStateFlow()

    val services get() = search.searchedServices
    val offeredLanguages: List<LanguageTag> get() = search.offeredLanguages

    private val jobs = mutableListOf<Job>()
    private var matchJob: Job? = null

    /** Opens the search of [chapterId], which keeps what it found while the same episode plays. */
    fun open(chapterId: Long) {
        scope.launch { search.refreshDownloads() }
        if (mutableState.value?.chapterId == chapterId) return
        jobs.forEach(Job::cancel)
        jobs.clear()
        mutableState.value = VideoPlayerOnlineSubtitlesState(
            chapterId = chapterId,
            episode = null,
            matched = null,
            languages = emptyList(),
            leftOut = emptySet(),
            results = VideoPlayerSubtitleResults.Matching,
            added = emptyList(),
            picks = emptyMap(),
            attempt = 0,
        )
        jobs += scope.launch {
            addedSubtitles.of(chapterId).collect { added -> update(chapterId) { copy(added = added) } }
        }
        jobs += scope.launch {
            search.languages.collect { languages ->
                update(chapterId) { copy(languages = languages, leftOut = leftOut intersect languages.toSet()) }
            }
        }
        jobs += scope.launch {
            mutableState.map { it?.takeIf { state -> state.chapterId == chapterId }?.searchKey }
                .distinctUntilChanged()
                .collectLatest { key -> if (key != null) search(chapterId, key) }
        }
        matchJob = scope.launch {
            val episode = episodes.episode(chapterId)
            update(chapterId) { copy(episode = episode) }
            if (episode == null) {
                update(chapterId) { copy(results = VideoPlayerSubtitleResults.Answered(emptyList())) }
                return@launch
            }
            match(chapterId, episode, after = null)
        }.also(jobs::add)
    }

    /** Finds the target again once [picked], a change of the episode's series match, is kept. */
    fun mediaMatchPicked(picked: Job) {
        val current = mutableState.value ?: return
        val episode = current.episode ?: return
        matchJob?.cancel()
        update(current.chapterId) { copy(matched = null, results = VideoPlayerSubtitleResults.Matching) }
        matchJob = scope.launch { match(current.chapterId, episode, after = picked) }.also(jobs::add)
    }

    fun toggleLanguage(language: LanguageTag) {
        val current = mutableState.value ?: return
        val leftOut = if (language in current.leftOut) current.leftOut - language else current.leftOut + language
        // The search needs a language to search in.
        if (current.languages.none { it !in leftOut }) return
        update(current.chapterId) { copy(leftOut = leftOut) }
    }

    fun setLanguages(languages: Set<LanguageTag>) {
        scope.launch { search.setLanguages(languages) }
    }

    fun retry() {
        val current = mutableState.value ?: return
        val episode = current.episode
        if (current.matched == null && episode != null) {
            matchJob?.cancel()
            matchJob = scope.launch { match(current.chapterId, episode, after = null) }.also(jobs::add)
            return
        }
        update(current.chapterId) { copy(attempt = attempt + 1) }
    }

    /** Plays [found], downloading and adding it to the episode first unless it is added already. */
    fun pick(found: FoundSubtitle) {
        val current = mutableState.value ?: return
        val chapterId = current.chapterId
        current.addedFor(found)?.let { added ->
            onAdded(chapterId, current.added, added.subtitle)
            return
        }
        if (current.picks[found.addedKey] == VideoPlayerSubtitlePick.Downloading) return
        update(chapterId) { copy(picks = picks + (found.addedKey to VideoPlayerSubtitlePick.Downloading)) }
        scope.launch {
            val failed = when (val downloaded = search.download(found)) {
                is SubtitleDownloadResult.Downloaded -> try {
                    val track = addedSubtitles.add(chapterId, found, downloaded)
                    onAdded(chapterId, addedSubtitles.current(chapterId), track.subtitle)
                    null
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e) { "Couldn't keep an added subtitle" }
                    VideoPlayerSubtitlePick.Failed(reached = true)
                }
                // The page tells from the service's downloads that none are left.
                is SubtitleDownloadResult.LimitReached -> null
                is SubtitleDownloadResult.Failed -> VideoPlayerSubtitlePick.Failed(downloaded.reached)
            }
            update(chapterId) {
                copy(picks = if (failed == null) picks - found.addedKey else picks + (found.addedKey to failed))
            }
        }
    }

    fun remove(added: AddedSubtitleTrack) {
        scope.launch { addedSubtitles.remove(added.row.id) }
    }

    private suspend fun match(chapterId: Long, episode: MediaMatchEpisode, after: Job?) {
        after?.join()
        val matched = targets.target(episode)
        update(chapterId) { copy(matched = matched) }
    }

    private suspend fun search(chapterId: Long, key: SearchKey) {
        // With no language the services keep picked, there is nothing to search in.
        if (key.languages.isEmpty()) {
            update(chapterId) { copy(results = VideoPlayerSubtitleResults.Answered(emptyList())) }
            return
        }
        update(chapterId) { copy(results = VideoPlayerSubtitleResults.Searching) }
        val results = search.search(
            SubtitleSearchQuery(
                target = key.target,
                languages = key.languages,
                machineTranslated = search.preferences.machineTranslated.get(),
            ),
        )
        update(chapterId) { copy(results = VideoPlayerSubtitleResults.Answered(results)) }
    }

    private inline fun update(
        chapterId: Long,
        crossinline change: VideoPlayerOnlineSubtitlesState.() -> VideoPlayerOnlineSubtitlesState,
    ) {
        mutableState.update { state -> state?.takeIf { it.chapterId == chapterId }?.change() ?: state }
    }

    private data class SearchKey(val target: SubtitleTarget, val languages: List<LanguageTag>, val attempt: Int)

    private val VideoPlayerOnlineSubtitlesState.searchKey: SearchKey?
        get() {
            val target = matched?.target ?: return null
            return SearchKey(target, searchedLanguages, attempt)
        }
}
