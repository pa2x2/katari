package eu.kanade.tachiyomi.ui.video.player

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.entry.interactions.anime.addedsubtitle.AddedSubtitleTrack
import app.katari.entry.interactions.anime.addedsubtitle.AddedSubtitles
import app.katari.entry.interactions.anime.introtimes.aniskip.AniSkipLookup
import app.katari.entry.interactions.anime.introtimes.aniskip.AniSkipMatchSource
import app.katari.entry.interactions.anime.introtimes.introdb.IntroDbTimes
import app.katari.entry.interactions.anime.introtimes.theintrodb.MediaTimesLookup
import app.katari.entry.interactions.anime.introtimes.theintrodb.TheIntroDbMatchSource
import app.katari.entry.interactions.anime.introtimes.theintrodb.TheIntroDbTimes
import app.katari.entry.interactions.anime.media.session.AnimeMediaSessionProcessor
import app.katari.entry.interactions.anime.mediamatch.MediaMatchEpisodeReader
import app.katari.entry.interactions.anime.mediamatch.MediaMatchLookup
import app.katari.entry.interactions.anime.mediamatch.MediaMatchScope
import app.katari.entry.interactions.anime.onlinesubtitle.SubtitleTargetLookup
import app.katari.entry.interactions.anime.state.placeIn
import app.katari.entry.interactions.anime.stream.ResolvedStreamCache
import app.katari.entry.interactions.anime.stream.isAdded
import app.katari.entry.interactions.anime.stream.servedOnDevice
import app.katari.entry.interactions.anime.stream.streamChoiceKey
import app.katari.entry.interactions.anime.stream.streamDisplayLabel
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.download.EntryDownloadState
import app.katari.entry.interactions.media.handoff.EntryProgressOffers
import app.katari.entry.interactions.media.session.EntryMediaSessionActivitySession
import app.katari.entry.interactions.media.session.EntryMediaSessionEvent
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.player.PlaybackSpeed
import app.katari.entry.interactions.runtime.usage.ReadingSessionReport
import app.katari.entry.interactions.runtime.usage.interceptor
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.settings.PictureEnhancementBindings
import app.katari.entry.interactions.source.EntryChildUnlocking
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.EntrySourceSettingsFeature
import app.katari.entry.interactions.source.EntrySourceSettingsResolution
import app.katari.entry.interactions.source.EntryWebViewFeature
import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.entry.interactions.viewer.EntryChildWindow
import app.katari.entry.interactions.viewer.arrival.ChapterAhead
import app.katari.entry.interactions.viewer.arrival.ChapterArrival
import app.katari.entry.interactions.viewer.arrival.ChapterArrivals
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadConsent
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadNeededException
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadQuestion
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSources
import app.katari.entry.interactions.viewer.single.ViewedSingleTitles
import app.katari.subtitlesearch.api.SubtitleSearch
import app.katari.video.engine.spi.loading.resolvedRequest
import eu.kanade.tachiyomi.source.entry.PlaybackDescriptor
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.VideoPlaybackOption
import eu.kanade.tachiyomi.source.entry.VideoStream
import eu.kanade.tachiyomi.source.entry.VideoSubtitle
import eu.kanade.tachiyomi.source.media.copy
import eu.kanade.tachiyomi.ui.video.player.engine.VideoPlayerEngine
import eu.kanade.tachiyomi.ui.video.player.engine.VideoPlayerEngineRun
import eu.kanade.tachiyomi.ui.video.player.handoff.VideoPlayerProgressOffers
import eu.kanade.tachiyomi.ui.video.player.introtimes.VideoPlayerIntroTimes
import eu.kanade.tachiyomi.ui.video.player.introtimes.VideoPlayerIntroTimesMatch
import eu.kanade.tachiyomi.ui.video.player.onlinesubtitles.VideoPlayerOnlineSubtitles
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureEnhancement
import eu.kanade.tachiyomi.ui.video.player.quality.pickedQuality
import eu.kanade.tachiyomi.ui.video.player.quality.selectionFor
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoProblemAction
import eu.kanade.tachiyomi.ui.video.player.recovery.VideoSwitchFailure
import eu.kanade.tachiyomi.ui.video.player.recovery.isUnofferedPick
import eu.kanade.tachiyomi.ui.video.player.recovery.sourceChoice
import eu.kanade.tachiyomi.ui.video.player.recovery.switchTarget
import eu.kanade.tachiyomi.ui.video.player.server.ServerFallback
import eu.kanade.tachiyomi.ui.video.player.server.ServerFallbackNotice
import eu.kanade.tachiyomi.ui.video.player.server.allowsServerFallback
import eu.kanade.tachiyomi.ui.video.player.server.playingServer
import eu.kanade.tachiyomi.ui.video.player.server.withServersListedBefore
import eu.kanade.tachiyomi.ui.video.player.subtitle.VideoSubtitleAppearance
import eu.kanade.tachiyomi.ui.video.player.subtitle.ownSubtitleLook
import eu.kanade.tachiyomi.ui.video.player.subtitle.subtitleDefault
import eu.kanade.tachiyomi.ui.video.player.subtitle.timing.VideoPlayerSubtitleTiming
import eu.kanade.tachiyomi.ui.video.player.subtitle.withOwnSubtitleLook
import eu.kanade.tachiyomi.ui.video.player.tracks.VideoPlayerAudioTrackOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import okhttp3.Interceptor
import tachiyomi.core.common.preference.TriState
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterGroup
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.model.MatchedMedia
import tachiyomi.domain.entry.model.PictureFraming
import tachiyomi.domain.entry.model.PlaybackPreferences
import tachiyomi.domain.entry.model.PlayerEngineOverride
import tachiyomi.domain.entry.model.PlayerQualityMode
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.domain.entry.model.progressResourceKey
import tachiyomi.domain.entry.repository.ChapterGroupExpansionRepository
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.MergedMemberExpansionRepository
import tachiyomi.domain.entry.repository.PlaybackPreferencesRepository
import tachiyomi.domain.entry.repository.SubtitleTimingRepository
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.domain.entry.service.MergedReading
import tachiyomi.domain.entry.service.expansionSession
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.domain.source.service.SourceFix
import tachiyomi.domain.source.service.SourceInfoNames
import tachiyomi.source.local.server.ServerFileException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

private const val PRELOAD_MAX_AGE_MS = 30_000L

internal class VideoPlayerViewModel(
    private val savedState: SavedStateHandle,
    private val resolveVideoStream: VideoStreamResolver,
    private val playbackPreferencesRepository: PlaybackPreferencesRepository,
    private val entryChapterRepository: EntryChapterRepository,
    private val getEntryWithChapters: GetEntryWithChapters,
    private val entryMergeNavigationFeature: EntryMergeNavigationFeature,
    private val entryRepository: EntryRepository,
    private val sourceNames: SourceInfoNames,
    mergedMemberExpansionRepository: MergedMemberExpansionRepository,
    private val entryChapterGroupRepository: EntryChapterGroupRepository,
    chapterGroupExpansionRepository: ChapterGroupExpansionRepository,
    private val childListFeature: EntryChildListFeature,
    private val entryProgressRepository: EntryProgressRepository,
    private val mediaSession: AnimeMediaSessionProcessor,
    private val webViewFeature: EntryWebViewFeature,
    private val sourceErrors: SourceErrorMessages,
    private val missingSources: ViewedMissingSources,
    private val chapterArrivals: ChapterArrivals,
    internal val childUnlocking: EntryChildUnlocking,
    private val sourceSettingsFeature: EntrySourceSettingsFeature,
    private val downloadRuntime: EntryDownloadRuntimeFeature,
    private val downloadActions: EntryDownloadActionFeature,
    private val libraryPreferences: LibraryPreferences,
    private val playerPreferences: AnimePlayerPreferences,
    private val pictureEnhancement: VideoPictureEnhancement,
    mediaMatchEpisodes: MediaMatchEpisodeReader,
    aniSkipLookup: AniSkipLookup,
    private val mediaMatches: MediaMatchLookup,
    mediaTimes: MediaTimesLookup,
    theIntroDbTimes: TheIntroDbTimes,
    introDbTimes: IntroDbTimes,
    progressOffers: EntryProgressOffers,
    subtitleTimings: SubtitleTimingRepository,
    private val addedSubtitles: AddedSubtitles,
    subtitleSearch: SubtitleSearch,
    subtitleTargets: SubtitleTargetLookup,
    internal val sessionReport: ReadingSessionReport,
    singleTitles: ViewedSingleTitles,
    private val persistenceScope: CoroutineScope,
    private val resolveDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val persistenceDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val now: () -> Long = { System.currentTimeMillis() },
) : ViewModel() {

    private val mutableState = MutableStateFlow<State>(State.Loading())
    val state = mutableState.asStateFlow()

    val singleTitle = singleTitles.start(viewModelScope)

    /** Asked before an episode the viewer opens downloads on a network that costs them. */
    val downloadQuestion = ChapterDownloadQuestion()

    /** Counts the watched player's requests for its stream as the session's waits on its source. */
    val streamRequests: Interceptor = sessionReport.sourceWait.interceptor()

    val introTimes = VideoPlayerIntroTimes(
        viewModelScope,
        mediaMatchEpisodes,
        aniSkipLookup,
        mediaTimes,
        theIntroDbTimes,
        introDbTimes,
    )
    val aniSkipMatch = VideoPlayerIntroTimesMatch(viewModelScope, AniSkipMatchSource(aniSkipLookup))
    val theIntroDbMatch =
        VideoPlayerIntroTimesMatch(viewModelScope, TheIntroDbMatchSource(mediaMatches, mediaTimes, theIntroDbTimes))
    val introDbMatch =
        VideoPlayerIntroTimesMatch(viewModelScope, TheIntroDbMatchSource(mediaMatches, mediaTimes, introDbTimes))

    // Its source's times are never asked for: the match page opened from the subtitle search only picks the match.
    val subtitleMatch = VideoPlayerIntroTimesMatch(
        viewModelScope,
        TheIntroDbMatchSource(mediaMatches, mediaTimes, theIntroDbTimes),
        asksTimes = false,
    )
    val onlineSubtitles = VideoPlayerOnlineSubtitles(
        scope = viewModelScope,
        search = subtitleSearch,
        episodes = mediaMatchEpisodes,
        targets = subtitleTargets,
        addedSubtitles = addedSubtitles,
        onAdded = ::showAddedSubtitle,
    )
    val progressOffers = VideoPlayerProgressOffers(
        scope = viewModelScope,
        offers = progressOffers,
        ready = mutableState,
        readyStates = mutableState.filterIsInstance<State.Ready>(),
    )

    val subtitleTiming = VideoPlayerSubtitleTiming(
        scope = viewModelScope,
        timings = subtitleTimings,
        episodes = mutableState.filterIsInstance<State.Ready>().map { it.chapterId },
        subtitles = mutableState.filterIsInstance<State.Ready>().map { it.playback.currentSubtitle },
        persistenceScope = persistenceScope,
        persistenceDispatcher = persistenceDispatcher,
    )

    private val memberExpansion = mergedMemberExpansionRepository.expansionSession(
        scope = viewModelScope,
        memberIds = mutableState.filterIsInstance<State.Ready>().map { it.memberIds },
    )

    /** Merged members whose episodes the drawer lists; the playing member opens until it is toggled. */
    val expandedMemberIds: StateFlow<Set<Long>> = combine(
        memberExpansion.state,
        mutableState.filterIsInstance<State.Ready>().map { it.ownerEntryId },
    ) { expansion, playingMemberId -> expansion.shown(playingMemberId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    fun toggleMemberExpanded(memberId: Long) {
        val ready = mutableState.value as? State.Ready ?: return
        memberExpansion.toggle(memberId, ready.ownerEntryId)
    }

    private val groupExpansion = chapterGroupExpansionRepository.expansionSession(
        scope = viewModelScope,
        entryIds = mutableState.filterIsInstance<State.Ready>().map { it.memberIds },
    )

    /** Groups of episodes the drawer lists; the playing episode's group opens until it is toggled. */
    val expandedGroupIds: StateFlow<Set<ChapterGroupId>> = combine(
        groupExpansion.state,
        mutableState.filterIsInstance<State.Ready>().map { it.playingGroupId },
    ) { expansion, playingGroupId -> expansion.shown(playingGroupId) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    fun toggleGroupExpanded(group: ChapterGroupId) {
        val ready = mutableState.value as? State.Ready ?: return
        groupExpansion.toggle(group, ready.playingGroupId)
    }

    private var initialized = false
    private var playbackSession: VideoPlaybackSession? = null
    private val activitySession = EntryMediaSessionActivitySession()
    private val persistMutex = Mutex()

    /**
     * The last progress save, which finishes after every earlier one: they take turns. A host whose process may end
     * right after the player closes, as the desktop app's on quitting, waits for it.
     */
    var playbackPersistence: Job? = null
        private set
    private val preferencesMutex = Mutex()

    /** The title the player was opened for, as the library shows it. */
    var visibleEntryId: Long = INVALID_ID
        private set
    private var ownerEntryId: Long = INVALID_ID

    /** The episode on screen, or the first one while it opens. */
    var chapterId: Long = INVALID_ID
        private set
    private var bypassMerge: Boolean = false
    private var sessionPlaybackSpeed: PlaybackSpeed =
        savedState.get<Int>(SESSION_PLAYBACK_SPEED_KEY)?.let(PlaybackSpeed::nearest) ?: PlaybackSpeed.NORMAL
    private var defaultPlaybackSpeed: PlaybackSpeed = PlaybackSpeed.NORMAL

    // Carried into each episode the session opens, where the player looks for a track with the same key.
    private var sessionAudioTrackKey: String? = null
    private var applySelectionJob: Job? = null
    private var previewSelectionJob: Job? = null
    private val selectionResultCache = LinkedHashMap<SelectionCacheKey, ResolveVideoStream.Result.Success>()
    private val resolvedStreams = ResolvedStreamCache()
    private var serverFallback = ServerFallback()
    private val episodeAhead = ChapterAhead(viewModelScope, chapterArrivals)
    private var nextChapterPreloadJob: Job? = null
    private var nextChapterPreload: PreloadedEpisode? = null
    private var loadingState = State.Loading()
    private var loadingSourceName: String? = null

    // Opening the episode the player started on, or one picked on its problem or loading screen.
    private var loadJob: Job? = null

    // Opening another episode over the one on screen, which the viewer may cancel.
    private var episodeChangeJob: Job? = null

    // Auto's move to mpv, carried into the streams and episodes opened after it so each doesn't fail first again.
    private var sessionEngineRun: VideoPlayerEngineRun? = null

    // The engines that showed a frame this session, the last one last, for its usage report
    private val enginesPlayed = linkedSetOf<String>()

    init {
        // The default look changes in Settings while the player plays in picture-in-picture, and on other devices
        viewModelScope.launch {
            playerPreferences.defaultSubtitleLookChanges().collect {
                val default = playerPreferences.subtitleDefault()
                mutableState.update { state ->
                    if (state is State.Ready) {
                        state.copy(
                            playback = state.playback.copy(subtitleDefault = default),
                        )
                    } else {
                        state
                    }
                }
            }
        }
        // Subtitles added to the playing episode, here or on another device, join the ones its stream comes with.
        viewModelScope.launch {
            mutableState.filterIsInstance<State.Ready>().map { it.chapterId }.distinctUntilChanged()
                .flatMapLatest { chapterId -> addedSubtitles.of(chapterId).map { chapterId to it } }
                .collect { (chapterId, added) -> showAdded(chapterId, added.map(AddedSubtitleTrack::subtitle)) }
        }
        // What an updated extension's old sources answered no longer holds, as its links may lead to their own servers.
        viewModelScope.launch {
            resolveVideoStream.sourceReplacements.collect {
                clearSelectionResultCache()
                nextChapterPreload = null
                resolvedStreams.clear()
            }
        }
    }

    /**
     * Keeps [media] as the series match of [scope], or None when null, for intro times from TheIntroDB and IntroDB and
     * for the subtitle search alike, and has each look again.
     */
    fun pickMediaMatch(scope: MediaMatchScope, media: MatchedMedia?) {
        // The pick is kept even when the lookups after it are cancelled by the next episode.
        val picked = viewModelScope.launch { mediaMatches.pick(scope, media) }
        introTimes.mediaMatchPicked(picked)
        onlineSubtitles.mediaMatchPicked(picked)
    }

    /** Shows [added], the playing episode's added subtitles after [picked] was added, and picks it as the viewer did. */
    fun showAddedSubtitle(chapterId: Long, added: List<AddedSubtitleTrack>, picked: VideoSubtitle) {
        showAdded(chapterId, added.map(AddedSubtitleTrack::subtitle))
        if ((mutableState.value as? State.Ready)?.chapterId == chapterId) {
            selectSubtitle(VideoPlayerSubtitleSelection.External(picked))
        }
    }

    // An added subtitle showing is followed by its key, as its label changes while another in its language is added.
    // A removed one gives way to the subtitle the episode starts with.
    private fun showAdded(chapterId: Long, added: List<VideoSubtitle>) {
        val current = mutableState.value as? State.Ready ?: return
        if (current.chapterId != chapterId) return
        val stream = current.playback.currentStream.withAdded(added)
        if (stream.subtitles == current.playback.currentStream.subtitles) return
        val selection = when (val showing = current.playback.currentSubtitle) {
            is VideoPlayerSubtitleSelection.External if showing.subtitle.isAdded ->
                added.firstOrNull { it.key == showing.subtitle.key }
                    ?.let(VideoPlayerSubtitleSelection::External)
                    ?: VideoPlayerSubtitleSelection.Default
            else -> showing
        }
        mutableState.value = current.copy(
            stream = stream,
            playback = current.playback.copy(currentStream = stream, currentSubtitle = selection),
        )
    }

    fun init(
        entryId: Long,
        chapterId: Long,
        ownerEntryId: Long = entryId,
        bypassMerge: Boolean = false,
        startPositionMs: Long? = null,
        defaultPlaybackSpeed: PlaybackSpeed = PlaybackSpeed.NORMAL,
    ) {
        if (initialized) return
        initialized = true
        // Asked once: a player brought back after its process died carries on from where it saved, not from here.
        val start = startPositionMs?.takeUnless { savedState.get<Boolean>(START_POSITION_TAKEN_KEY) == true }
        savedState[START_POSITION_TAKEN_KEY] = true
        this.defaultPlaybackSpeed = defaultPlaybackSpeed
        // A speed saved across process death outranks the default the player starts with.
        if (savedState.get<Int>(SESSION_PLAYBACK_SPEED_KEY) == null) sessionPlaybackSpeed = defaultPlaybackSpeed
        this.visibleEntryId = entryId
        this.ownerEntryId = ownerEntryId
        this.chapterId = chapterId
        this.bypassMerge = bypassMerge
        savedState[VIDEO_ID_KEY] = entryId
        savedState[OWNER_VIDEO_ID_KEY] = ownerEntryId
        savedState[EPISODE_ID_KEY] = chapterId
        savedState[BYPASS_MERGE_KEY] = bypassMerge

        loadJob = viewModelScope.launch {
            val chapter = runCatching { entryChapterRepository.getChapterById(chapterId) }.getOrNull()
            // The episode's own entry: a merged entry's member, whose source is the one asked.
            val member = runCatching { entryRepository.getEntryById(chapter?.entryId ?: ownerEntryId) }.getOrNull()
            member?.let { sessionReport.sourceKnown(it.source) }
            val visible = runCatching { entryRepository.getEntryById(entryId) }.getOrNull()
            val single = visible != null && singleTitle.open(visible)
            loadingSourceName = member?.let(sourceNames::of)
            val heading = headingTitles(visible = visible, member = member)
            loadingState = State.Loading(
                title = heading.title,
                memberTitle = heading.memberTitle,
                episodeName = chapter?.name?.takeUnless { single },
                episodeNumber = chapter?.numberLabel,
            )
            if (mutableState.value is State.Loading) mutableState.value = loadingState
            resolvePlayback(initial = true, preservePositionMs = start?.coerceAtLeast(0L))
        }
    }

    fun retry() {
        if (mutableState.value !is State.Error) return
        resolvedStreams.clear()
        serverFallback = ServerFallback()
        loadJob = viewModelScope.launch {
            resolvePlayback(initial = true)
        }
    }

    /**
     * Returns once an update replaced the source instance [playing]'s stream needs: a stream served on this device
     * stops with the instance that listed it. Never returns for any other stream.
     */
    suspend fun awaitStreamSourceReplaced(playing: State.Ready) {
        val source = playing.streamSource?.takeIf { playing.stream.servedOnDevice } ?: awaitCancellation()
        resolveVideoStream.awaitReplacement(source)
    }

    fun retryCurrentPlayback(positionMs: Long) {
        val current = settledReady() ?: return
        // The link that failed may have expired; ask the source for fresh ones.
        resolvedStreams.clear()
        viewModelScope.launch {
            resolvePlayback(
                selection = current.playback.persistedSourceSelection,
                preservePositionMs = positionMs.coerceAtLeast(0L),
                showLoading = false,
            )
        }
    }

    /**
     * Plays on from [selection], keeping [quality] for the title, the one its stream or source quality stands for when
     * the viewer picked that. An empty selection drops the title's own dub, server, stream and quality for the ones
     * Katari picks.
     */
    fun applySourceSelection(selection: PlaybackSelection, quality: VideoAdaptiveQualityPreference? = null) {
        val current = settledReady() ?: return
        val pickedQuality = quality ?: current.playback.displayedPlaybackData
            .pickedQuality(from = current.playback.persistedSourceSelection, picked = selection)
        previewSelectionJob?.cancel()
        applySelectionJob?.cancel()
        // A server the viewer picks is the one they want to see fail, if it does.
        serverFallback =
            ServerFallback(
                explicitPick = selection.serverKey != null &&
                    selection.serverKey != current.playback.sourceSelection.serverKey,
            )
        applySelectionJob = viewModelScope.launch {
            val preservedSubtitle = current.playback.currentSubtitle
            // The quality is the viewer's to keep; the dub, server and stream are saved only once they play.
            saveQualityPick(current.ownerEntryId, selection, pickedQuality)
            if (!isActive) return@launch
            resolvePlayback(
                selection = selection,
                pickedFrom = current.playback.sourceSelection,
                explicitStreamPick = selection.streamKey != null &&
                    selection.streamKey != current.playback.sourceSelection.streamKey,
                preservePositionMs = current.resumePositionMs,
                showLoading = false,
                requestedSubtitle = preservedSubtitle,
            )
        }
    }

    private suspend fun saveQualityPick(
        entryId: Long,
        selection: PlaybackSelection,
        quality: VideoAdaptiveQualityPreference?,
    ) {
        updatePlaybackPreferences(entryId) { saved ->
            val kept = saved.copy(sourceQualityKey = selection.sourceQualityKey)
            quality?.let(kept::withAdaptiveQuality) ?: kept
        }
    }

    /**
     * Lists a drafted dub's or server's options for the playing episode's settings, or for the picker of the episode
     * the player is opening or failed to open. A failure stays on the preview, where the rows offer to ask again.
     */
    fun previewSourceSelection(selection: PlaybackSelection) {
        preview(sourcePreviewTarget() ?: return, selection)
    }

    /** As [previewSourceSelection], for the picker of another episode that couldn't be opened. */
    fun previewEpisodeChangeSelection(selection: PlaybackSelection) {
        preview(episodeChangePreviewTarget() ?: return, selection)
    }

    private fun preview(target: PreviewTarget, selection: PlaybackSelection) {
        if (selection.dubKey == target.listed.dubKey && selection.serverKey == target.listed.serverKey) {
            previewSelectionJob?.cancel()
            target.write(VideoPlaybackPreviewState())
            return
        }

        val currentPreview = target.read() ?: return
        if (currentPreview.selection == selection && currentPreview.isLoading) return

        val cachedPreview = cachedSelectionResult(target.episodeId, selection)
        if (cachedPreview != null) {
            target.write(cachedPreview.toPreview(selection))
            return
        }

        previewSelectionJob?.cancel()
        target.write(VideoPlaybackPreviewState(selection = selection, isLoading = true))
        previewSelectionJob = viewModelScope.launch {
            val result = try {
                withContext(resolveDispatcher) {
                    resolveVideoStream(
                        entryId = target.visibleEntryId,
                        chapterId = target.episodeId,
                        ownerEntryId = target.ownerEntryId,
                        selection = selection,
                    )
                }
            } catch (_: CancellationException) {
                return@launch
            }
            if (target.read()?.selection != selection) return@launch

            when (result) {
                is ResolveVideoStream.Result.Success -> if (
                    isUnofferedPick(
                        listed = target.listed,
                        picked = selection,
                        answered = result.playbackData.selection,
                    )
                ) {
                    target.write(VideoPlaybackPreviewState(selection = selection, notOffered = true))
                } else {
                    cacheSelectionResult(target.episodeId, selection, result)
                    target.write(result.toPreview(selection))
                }
                is ResolveVideoStream.Result.Error -> target.write(
                    VideoPlaybackPreviewState(selection = selection, failed = true),
                )
            }
        }
    }

    /**
     * The episode a source preview lists options for, the selection those are drafted from, and where the preview
     * is kept in the state, read and written as the state is at that moment.
     */
    private class PreviewTarget(
        val listed: PlaybackSelection,
        val visibleEntryId: Long,
        val ownerEntryId: Long,
        val episodeId: Long,
        val read: () -> VideoPlaybackPreviewState?,
        val write: (VideoPlaybackPreviewState) -> Unit,
    )

    private fun sourcePreviewTarget(): PreviewTarget? {
        val listed = when (val current = mutableState.value) {
            is State.Ready -> settledReady()?.playback?.sourceSelection
            is State.Error -> current.choices?.selection
            is State.Loading -> current.choices?.selection
        } ?: return null
        return PreviewTarget(
            listed = listed,
            visibleEntryId = visibleEntryId,
            ownerEntryId = ownerEntryId,
            episodeId = chapterId,
            read = {
                when (val current = mutableState.value) {
                    is State.Ready -> current.playback.preview
                    is State.Error -> current.preview
                    is State.Loading -> current.preview
                }
            },
            write = { preview ->
                mutableState.value = when (val current = mutableState.value) {
                    is State.Ready -> current.copy(playback = current.playback.copy(preview = preview))
                    is State.Error -> current.copy(preview = preview)
                    is State.Loading -> current.copy(preview = preview).also { loadingState = it }
                }
            },
        )
    }

    private fun episodeChangePreviewTarget(): PreviewTarget? {
        val failed = failedEpisodeChange() ?: return null
        val listed = failed.choices?.selection ?: return null
        return PreviewTarget(
            listed = listed,
            visibleEntryId = failed.visibleEntryId,
            ownerEntryId = failed.ownerEntryId,
            episodeId = failed.episodeId,
            read = { failedEpisodeChange()?.takeIf { it.episodeId == failed.episodeId }?.preview },
            write = { preview ->
                val current = mutableState.value as? State.Ready
                val change = failedEpisodeChange()
                if (current != null && change?.episodeId == failed.episodeId) {
                    mutableState.value = current.copy(episodeChange = change.copy(preview = preview))
                }
            },
        )
    }

    private fun failedEpisodeChange(): EpisodeChange.Failed? =
        (mutableState.value as? State.Ready)?.episodeChange as? EpisodeChange.Failed

    /**
     * The episode on screen while no other episode is opening. Asking for streams again, or for another episode, waits
     * until that one plays, fails or is cancelled, so one request runs at a time and none answers for the wrong one.
     */
    private fun settledReady(): State.Ready? =
        (mutableState.value as? State.Ready)?.takeIf { it.episodeChange !is EpisodeChange.Loading }

    /**
     * Opens the episode that failed or is still opening with [selection], picked on its problem or loading screen,
     * in place of the attempt under way. A server picked there is the viewer's to see fail; the servers that failed
     * stay marked while the dub stays the same.
     */
    fun openWithSelection(selection: PlaybackSelection) {
        val (listed, failedServerKeys) = when (val current = mutableState.value) {
            is State.Error -> current.choices to current.failedServerKeys
            is State.Loading -> current.choices to current.failedServerKeys
            is State.Ready -> return
        }
        val listedSelection = listed?.selection ?: return
        loadJob?.cancel()
        previewSelectionJob?.cancel()
        serverFallback = if (selection.dubKey == listedSelection.dubKey) {
            ServerFallback(
                tried = failedServerKeys,
                explicitPick = selection.serverKey != listedSelection.serverKey,
            )
        } else {
            ServerFallback()
        }
        loadJob = viewModelScope.launch {
            // The quality is the viewer's to keep; the dub, server and stream are saved only once they play.
            saveQualityPick(ownerEntryId, selection, listed.pickedQuality(from = listedSelection, picked = selection))
            resolvePlayback(
                selection = selection,
                pickedFrom = listedSelection,
                initial = true,
                explicitStreamPick = selection.streamKey != null && selection.streamKey != listedSelection.streamKey,
                listedBefore = listed,
            )
        }
    }

    /**
     * Plays the title in [preference] from now on. A height the playing stream has no variant of switches to a stream
     * or source quality that has it, going on at the same place.
     */
    fun selectQuality(preference: VideoAdaptiveQualityPreference) {
        val current = mutableState.value as? State.Ready ?: return
        current.playback.selectionFor(preference)?.let { selection ->
            applySourceSelection(selection, preference)
            return
        }
        mutableState.value = current.copy(
            playback = current.playback.copy(currentAdaptiveQuality = preference),
        )
        viewModelScope.launch {
            updatePlaybackPreferences(current.ownerEntryId) { it.withAdaptiveQuality(preference) }
        }
    }

    /** The series keeps [appearance] as its own look, or follows the default while it matches it. */
    fun updateSubtitleAppearance(appearance: VideoSubtitleAppearance) {
        val current = mutableState.value as? State.Ready ?: return
        val own = appearance.normalized().takeIf { it != current.playback.subtitleDefault }
        if (own == current.playback.ownSubtitleLook) return
        mutableState.value = current.copy(playback = current.playback.copy(ownSubtitleLook = own))
        viewModelScope.launch {
            updatePlaybackPreferences(current.ownerEntryId) { it.withOwnSubtitleLook(own) }
        }
    }

    fun updateVariantHeights(heights: List<Int>) {
        val current = mutableState.value as? State.Ready ?: return
        mutableState.value = current.copy(
            playback = current.playback.copy(variantHeights = heights),
        )
    }

    fun updateSessionPlaybackSpeed(speed: PlaybackSpeed) {
        val normalizedSpeed = PlaybackSpeed.nearest(speed.hundredths)
        if (sessionPlaybackSpeed == normalizedSpeed) return
        sessionPlaybackSpeed = normalizedSpeed
        savedState[SESSION_PLAYBACK_SPEED_KEY] = normalizedSpeed.hundredths
        val current = mutableState.value as? State.Ready ?: return
        mutableState.value = current.copy(
            playback = current.playback.copy(sessionPlaybackSpeed = normalizedSpeed),
        )
    }

    /**
     * Puts the title's player settings back to the defaults and plays on with them, returning what they were for
     * [restorePlayerSettings]; null while an episode is opening, when there is nothing to reset.
     */
    suspend fun resetPlayerSettings(): PlayerSettingsSnapshot? {
        val ownerEntryId = settledReady()?.ownerEntryId ?: return null
        val savedSubtitleKey = playbackPreferencesRepository.getByEntryId(ownerEntryId)?.subtitleKey
        val current = settledReady()?.takeIf { it.ownerEntryId == ownerEntryId } ?: return null
        val before = PlayerSettingsSnapshot(
            playbackSpeed = sessionPlaybackSpeed,
            audioTrackKey = sessionAudioTrackKey,
            subtitle = current.playback.currentSubtitle,
            subtitleKey = savedSubtitleKey,
            pictureFraming = current.playback.pictureFraming,
        )
        applyPlayerSettings(
            current,
            PlayerSettingsSnapshot(
                playbackSpeed = defaultPlaybackSpeed,
                audioTrackKey = null,
                subtitle = resolvePersistedSubtitleSelection(null, current.playback.subtitles),
                subtitleKey = null,
                pictureFraming = PictureFraming.Fit,
            ),
        )
        return before
    }

    /** Plays on with [settings], the ones [resetPlayerSettings] replaced, saving them for the title again. */
    fun restorePlayerSettings(settings: PlayerSettingsSnapshot) {
        applyPlayerSettings(settledReady() ?: return, settings)
    }

    private fun applyPlayerSettings(current: State.Ready, settings: PlayerSettingsSnapshot) {
        sessionPlaybackSpeed = settings.playbackSpeed
        savedState[SESSION_PLAYBACK_SPEED_KEY] = settings.playbackSpeed.hundredths
        sessionAudioTrackKey = settings.audioTrackKey
        mutableState.value = current.copy(
            playback = current.playback.copy(
                sessionPlaybackSpeed = settings.playbackSpeed,
                currentAudioTrackKey = settings.audioTrackKey,
                currentSubtitle = settings.subtitle,
                pictureFraming = settings.pictureFraming,
            ),
        )
        viewModelScope.launch {
            updatePlaybackPreferences(current.ownerEntryId) { it.copy(subtitleKey = settings.subtitleKey) }
            updatePlaybackPreferences(current.visibleEntryId) { it.copy(pictureFraming = settings.pictureFraming) }
        }
    }

    /** Plays on from [positionMs] with a new player in [run]'s engine. */
    fun switchEngine(run: VideoPlayerEngineRun, positionMs: Long) {
        val current = mutableState.value as? State.Ready ?: return
        rememberEngineRun(run, current.playback.engineOverride)
        mutableState.value = current.copy(
            engineRun = run,
            resumePositionMs = positionMs.coerceAtLeast(0L),
            playbackRevision = current.playbackRevision + 1L,
        )
    }

    /**
     * Saves the title's engine choice, null for Auto, and plays on in [run]: from [positionMs] with a new player when
     * its engine is another than the one playing.
     */
    fun chooseEngine(override: PlayerEngineOverride?, run: VideoPlayerEngineRun, restart: Boolean, positionMs: Long) {
        val current = mutableState.value as? State.Ready ?: return
        rememberEngineRun(run, override)
        mutableState.value = current.copy(
            playback = current.playback.copy(engineOverride = override),
            engineRun = run,
            resumePositionMs = if (restart) positionMs.coerceAtLeast(0L) else current.resumePositionMs,
            playbackRevision = current.playbackRevision + if (restart) 1L else 0L,
        )
        viewModelScope.launch {
            updatePlaybackPreferences(current.ownerEntryId) { it.copy(playerEngine = override) }
        }
    }

    fun setPictureFraming(framing: PictureFraming) {
        val current = mutableState.value as? State.Ready ?: return
        if (current.playback.pictureFraming == framing) return
        mutableState.value = current.copy(playback = current.playback.copy(pictureFraming = framing))
        viewModelScope.launch {
            updatePlaybackPreferences(current.visibleEntryId) { it.copy(pictureFraming = framing) }
        }
    }

    fun markMpvHintShown() {
        val current = mutableState.value as? State.Ready ?: return
        if (current.playback.mpvHintShown) return
        mutableState.value = current.copy(playback = current.playback.copy(mpvHintShown = true))
        viewModelScope.launch {
            updatePlaybackPreferences(current.ownerEntryId) { it.copy(mpvHintShown = true) }
        }
    }

    private fun rememberEngineRun(run: VideoPlayerEngineRun, override: PlayerEngineOverride?) {
        sessionEngineRun = run.takeIf { override == null && !it.tryOnce && it.engine == VideoPlayerEngine.Mpv }
    }

    fun updateAudioTracks(tracks: List<VideoPlayerAudioTrackOption>) {
        val current = mutableState.value as? State.Ready ?: return
        if (current.playback.audioTracks == tracks) return
        mutableState.value = current.copy(playback = current.playback.copy(audioTracks = tracks))
    }

    fun selectAudioTrack(key: String) {
        sessionAudioTrackKey = key
        val current = mutableState.value as? State.Ready ?: return
        mutableState.value = current.copy(playback = current.playback.copy(currentAudioTrackKey = key))
    }

    fun updateSubtitleOptions(options: List<VideoPlayerSubtitleOption>) {
        val current = mutableState.value as? State.Ready ?: return
        if (current.playback.subtitleOptions == options) return
        mutableState.value = current.copy(
            playback = current.playback.copy(subtitleOptions = options),
        )
    }

    fun selectSubtitle(selection: VideoPlayerSubtitleSelection) {
        val current = mutableState.value as? State.Ready ?: return
        subtitleTiming.subtitlePicked(selection)
        if (current.playback.currentSubtitle != selection) {
            mutableState.value = current.copy(
                playback = current.playback.copy(currentSubtitle = selection),
            )
        }
        viewModelScope.launch {
            updatePlaybackPreferences(current.ownerEntryId) { it.copy(subtitleKey = subtitlePreferenceKey(selection)) }
        }
    }

    fun updateResolvedSubtitle(selection: VideoPlayerSubtitleSelection) {
        val current = mutableState.value as? State.Ready ?: return
        if (current.playback.currentSubtitle == selection) return
        mutableState.value = current.copy(
            playback = current.playback.copy(currentSubtitle = selection),
        )
    }

    /**
     * [settled] when the player paused or is being left rather than saving as it plays. A save for another episode than
     * the one shown comes from the player of the episode just left, and is dropped.
     */
    fun persistPlayback(
        episodeId: Long,
        positionMs: Long,
        durationMs: Long,
        activeDurationMs: Long = 0L,
        settled: Boolean = false,
    ) {
        val current = (mutableState.value as? State.Ready)?.takeIf { it.chapterId == episodeId } ?: return
        sessionReport.active(activeDurationMs.coerceAtLeast(0L).milliseconds)
        val safePositionMs = positionMs.coerceAtLeast(0L)
        val safeDurationMs = durationMs.coerceAtLeast(0L)
        val session = playbackSession ?: VideoPlaybackSession(
            current.ownerEntryId,
            current.chapterId,
            current.chapterResourceKey,
            activitySession,
        )
            .also { playbackSession = it }
        val snapshot = session.snapshot(
            positionMs = safePositionMs,
            durationMs = safeDurationMs,
            markers = current.stream.markers + introTimes.markersFor(current.chapterId),
            activeDurationMs = activeDurationMs,
        ) ?: return
        mutableState.value = current.copy(
            resumePositionMs = safePositionMs,
            playbackStateByChapterId = current.playbackStateByChapterId + (current.chapterId to snapshot.progressState),
        )
        if (snapshot.completedNow) sessionReport.finished(current.chapterId)

        // On the app's scope, so leaving the player, which ends the view model's, never cuts short the last save
        playbackPersistence = persistenceScope.launch(persistenceDispatcher) {
            persistMutex.withLock {
                val _ = mediaSession.onEvent(
                    EntryMediaSessionEvent.Progressed(
                        visibleEntry = current.entry,
                        child = current.childWindow.current,
                        progress = snapshot.progressState,
                        fraction = if (safeDurationMs > 0L) {
                            safePositionMs.toDouble() / safeDurationMs
                        } else {
                            0.0
                        },
                        activity = snapshot.activity,
                        settled = settled,
                    ),
                )
            }
        }
    }

    fun followSeek(positionMs: Long) {
        val current = mutableState.value as? State.Ready ?: return
        mutableState.value = current.copy(resumePositionMs = positionMs.coerceAtLeast(0L))
    }

    /**
     * Goes where the shown offer is: another episode plays from where the other device got to, which is its saved
     * progress now, or the position in this one is returned for the player to seek to.
     */
    fun goToProgressOffer(): Long? {
        val offer = progressOffers.offer.value ?: return null
        val current = mutableState.value as? State.Ready ?: return null
        progressOffers.dismiss()
        if (offer.episodeId == current.chapterId) return offer.positionMs
        changeEpisode(offer.episodeId, current.visibleEntryId, offer.ownerEntryId)
        return null
    }

    fun playPreviousEpisode() {
        val current = mutableState.value as? State.Ready ?: return
        changeEpisode(current.childWindow.adjacent(EntryChildDirection.PREVIOUS)?.id ?: return)
    }

    /**
     * Moves to the next server after the playing one failed before its first frame. False when automatic fallback
     * stops here, and the failure should be shown.
     */
    fun tryNextServer(positionMs: Long): Boolean {
        val current = settledReady() ?: return false
        val retry = nextServer(current.playback.playbackData) ?: return false
        viewModelScope.launch {
            resolvePlayback(
                selection = retry.selection,
                preservePositionMs = positionMs.coerceAtLeast(0L),
                showLoading = false,
                requestedSubtitle = current.playback.currentSubtitle,
                serverNotice = retry.notice,
                listedBefore = current.playback.playbackData,
            )
        }
        return true
    }

    /** [playing] showed its first frame in [engine], the name of the engine playing it. */
    fun firstFrameShown(playing: State.Ready, engine: String) {
        sessionReport.shown(downloaded = playing.playback.downloaded)
        enginesPlayed.remove(engine)
        enginesPlayed.add(engine)
        confirmPlayback(playing)
    }

    override fun onCleared() {
        sessionReport.endPlayback(engine = enginesPlayed.lastOrNull(), engineSwitched = enginesPlayed.size > 1)
    }

    /**
     * Saves the dub, server and stream [playing] plays as the title's, now that its first frame showed they work. A
     * choice that never plays, picked or reached by fallback, leaves the saved one in place.
     */
    private fun confirmPlayback(playing: State.Ready) {
        if (playing.playback.downloaded) return
        val selection = playing.playback.persistedSourceSelection
        viewModelScope.launch {
            updatePlaybackPreferences(playing.ownerEntryId) {
                it.copy(
                    dubKey = selection.dubKey,
                    serverKey = selection.serverKey,
                    streamKey = selection.streamKey,
                    sourceQualityKey = selection.sourceQualityKey,
                )
            }
        }
    }

    /** Tries the failed switch again, with links fetched afresh as a retry does. */
    fun retrySwitch() {
        val failure = (mutableState.value as? State.Ready)?.switchFailure ?: return
        resolvedStreams.clear()
        applySourceSelection(failure.selection)
    }

    fun dismissSwitchFailure() {
        val current = mutableState.value as? State.Ready ?: return
        mutableState.value = current.copy(switchFailure = null)
    }

    fun dismissServerNotice() {
        val current = mutableState.value as? State.Ready ?: return
        mutableState.value = current.copy(serverNotice = null)
    }

    fun dismissDownloadProblem() {
        val current = mutableState.value as? State.Ready ?: return
        mutableState.value = current.copy(downloadProblem = null)
    }

    /** Downloads the playing episode in place of its broken download, as its series was last downloaded. */
    fun downloadAgain() {
        val current = mutableState.value as? State.Ready ?: return
        dismissDownloadProblem()
        // The player may be closed before the download is queued
        persistenceScope.launch {
            val owner = entryRepository.getEntryById(current.ownerEntryId) ?: return@launch
            val _ = downloadActions.download(owner, listOf(current.childWindow.current), startNow = true)
        }
    }

    /** Where [reason] is fixed outside the player, when the app has a screen for it. */
    private suspend fun problemAction(reason: ResolveVideoStream.Reason): VideoProblemAction? = when (reason) {
        ResolveVideoStream.Reason.SourceNotFound -> VideoProblemAction.OpenExtensions
        ResolveVideoStream.Reason.EpisodeNotFound,
        ResolveVideoStream.Reason.EpisodeMismatch,
        -> visibleEntryId
            .takeIf { runCatching { entryRepository.getEntryById(it) }.getOrNull() != null }
            ?.let(VideoProblemAction::OpenEntry)
        else -> null
    }

    /**
     * Shows on the loading screen, while the stream's link resolves, the server it opens and the options the source
     * listed, which the screen offers to switch to.
     */
    private fun showListed(listed: ResolveVideoStream.Result.Success, serverNotice: ServerFallbackNotice?) {
        if (mutableState.value !is State.Loading) return
        val playbackData = listed.playbackData
        loadingState = loadingState.copy(
            step = serverNotice?.let(LoadingStep::FallingBack)
                ?: LoadingStep.opening(listed.source, playbackData),
            choices = playbackData.takeIf { it.sourceChoice() != null },
            failedServerKeys = serverFallback.tried,
        )
        mutableState.value = loadingState
    }

    /** The servers this episode failed on: those fallback moved away from, and the one [error] came from. */
    private fun failedServerKeys(error: ResolveVideoStream.Result.Error): Set<String> {
        val last = error.playbackData
            ?.takeIf { error.reason.allowsServerFallback }
            ?.let(::playingServer)
            ?.key
        return serverFallback.tried + listOfNotNull(last)
    }

    /** The server to open on after [error], when another server could avoid it and fallback may go on. */
    private fun nextServerAfter(error: ResolveVideoStream.Result.Error): ServerFallbackRetry? {
        if (!error.reason.allowsServerFallback) return null
        return error.playbackData?.let(::nextServer)
    }

    private fun nextServer(playbackData: PlaybackDescriptor): ServerFallbackRetry? {
        val failed = playingServer(playbackData) ?: return null
        val step = serverFallback.next(playbackData.servers, failed) ?: return null
        serverFallback = step.fallback
        return ServerFallbackRetry(
            selection = playbackData.selection.copy(serverKey = step.next.key, streamKey = null),
            notice = ServerFallbackNotice(step.failed.label, step.next.label, step.attempt, step.attempts),
        )
    }

    fun playNextEpisode() {
        val current = mutableState.value as? State.Ready ?: return
        changeEpisode(current.childWindow.adjacent(EntryChildDirection.NEXT)?.id ?: return)
    }

    fun bringNextEpisode() {
        val current = mutableState.value as? State.Ready ?: return
        val next = current.childWindow.adjacent(EntryChildDirection.NEXT) ?: return
        episodeAhead.bring(next) { entryRepository.getEntryById(next.entryId) }
    }

    /** Lists the next episode's streams ahead of time. Its link is resolved only once it plays: resolved links expire. */
    fun preloadNextEpisode() {
        val current = mutableState.value as? State.Ready ?: return
        val nextEpisodeId = current.childWindow.adjacent(EntryChildDirection.NEXT)?.id ?: return
        val selection = current.playback.persistedSourceSelection
        val existingPreload = nextChapterPreload
        if (
            existingPreload != null &&
            existingPreload.key.visibleChapterId == current.visibleEntryId &&
            existingPreload.key.chapterId == nextEpisodeId &&
            existingPreload.key.selection == selection.normalized() &&
            existingPreload.isFresh(now())
        ) {
            return
        }

        nextChapterPreloadJob?.cancel()
        nextChapterPreload = null
        nextChapterPreloadJob = viewModelScope.launch {
            val nextOwnerEntryId = entryChapterRepository.getChapterById(nextEpisodeId)?.entryId ?: current.ownerEntryId
            val preloadKey = PreloadedChapterKey(
                visibleChapterId = current.visibleEntryId,
                ownerChapterId = nextOwnerEntryId,
                chapterId = nextEpisodeId,
                selection = selection.normalized(),
            )
            if (nextChapterPreload?.key == preloadKey) {
                return@launch
            }
            val result = runCatching {
                withContext(resolveDispatcher) {
                    bringFile(nextEpisodeId, ChapterDownloadConsent.NOT_ASKED) {} ?: resolveVideoStream(
                        entryId = current.visibleEntryId,
                        chapterId = nextEpisodeId,
                        ownerEntryId = nextOwnerEntryId,
                        selection = selection,
                    )
                }
            }.getOrNull() as? ResolveVideoStream.Result.Success ?: return@launch

            nextChapterPreload = PreloadedEpisode(
                key = preloadKey,
                result = result,
                createdAtMillis = now(),
            )
            cacheSelectionResult(nextEpisodeId, result.playbackData.selection, result)
        }
    }

    fun playEpisode(
        visibleEntryId: Long,
        ownerEntryId: Long,
        episodeId: Long,
    ) {
        changeEpisode(episodeId, visibleEntryId, ownerEntryId)
    }

    /**
     * [pickedFrom] is the selection the viewer drafted [selection] from, when they picked it: an answer with another dub
     * or server than they picked then fails as [ResolveVideoStream.Reason.PickNotOffered] instead of playing.
     */
    private suspend fun resolvePlayback(
        selection: PlaybackSelection? = null,
        pickedFrom: PlaybackSelection? = null,
        preservePositionMs: Long? = null,
        initial: Boolean = false,
        showLoading: Boolean = true,
        requestedSubtitle: VideoPlayerSubtitleSelection? = null,
        changingEpisode: PendingEpisodeChange? = null,
        explicitStreamPick: Boolean = false,
        serverNotice: ServerFallbackNotice? = null,
        listedBefore: PlaybackDescriptor? = null,
    ) {
        val previousReady = (mutableState.value as? State.Ready)?.copy(episodeChange = null, switchFailure = null)
        previewSelectionJob?.cancel()
        nextChapterPreloadJob?.cancel()
        // A move to another server lists that server's streams again, so it says where it goes instead.
        loadingState = loadingState.copy(
            step = serverNotice?.let(LoadingStep::FallingBack),
            preview = VideoPlaybackPreviewState(),
        )
        mutableState.value = when {
            previousReady == null -> loadingState
            changingEpisode != null -> previousReady.copy(
                episodeChange = EpisodeChange.Loading(changingEpisode.episodeId, changingEpisode.episodeName),
            )
            showLoading -> loadingState
            else -> previousReady.copy(isSourceSwitching = true)
        }

        val targetSelection = selection ?: previousReady?.playback?.persistedSourceSelection
        val targetVisibleEntryId = changingEpisode?.visibleEntryId ?: visibleEntryId
        val targetOwnerEntryId = changingEpisode?.ownerEntryId ?: ownerEntryId
        val targetEpisodeId = changingEpisode?.episodeId ?: chapterId
        episodeAhead.giveWayTo(targetEpisodeId)
        val listed = consumeMatchingPreload(
            visibleEntryId = targetVisibleEntryId,
            ownerEntryId = targetOwnerEntryId,
            chapterId = targetEpisodeId,
            selection = targetSelection,
        ) ?: withContext(resolveDispatcher + sessionReport.sourceWait) {
            bringFile(targetEpisodeId, downloadQuestion, ::showArrival) ?: resolveVideoStream(
                entryId = targetVisibleEntryId,
                chapterId = targetEpisodeId,
                ownerEntryId = targetOwnerEntryId,
                selection = targetSelection,
                onAskSource = { if (serverNotice == null) showAskingSource() },
            )
        }
        val result = when (listed) {
            is ResolveVideoStream.Result.Success if pickedFrom != null && targetSelection != null &&
                isUnofferedPick(
                    listed = pickedFrom,
                    picked = targetSelection,
                    answered = listed.playbackData.selection,
                ) ->
                ResolveVideoStream.Result.Error(ResolveVideoStream.Reason.PickNotOffered, listed.playbackData)
            is ResolveVideoStream.Result.Success -> {
                showListed(listed, serverNotice)
                withContext(resolveDispatcher + sessionReport.sourceWait) {
                    resolveVideoStream.resolveLink(listed, resolvedStreams, explicitStreamPick)
                }
            }
            is ResolveVideoStream.Result.Error -> listed.withServersListedBefore(listedBefore, targetSelection)
        }
        if (result is ResolveVideoStream.Result.Error) {
            val step = nextServerAfter(result)
            if (step != null) {
                resolvePlayback(
                    selection = step.selection,
                    preservePositionMs = preservePositionMs,
                    initial = initial,
                    showLoading = showLoading,
                    requestedSubtitle = requestedSubtitle,
                    changingEpisode = changingEpisode,
                    serverNotice = step.notice,
                    listedBefore = result.playbackData,
                )
                return
            }
        }
        val outcome = when (result) {
            is ResolveVideoStream.Result.Success -> {
                cacheSelectionResult(result.chapter.id, result.playbackData.selection, result)
                buildReadyState(
                    result = result,
                    preservePositionMs = preservePositionMs,
                    preview = VideoPlaybackPreviewState(),
                    isSourceSwitching = false,
                    requestedSubtitle = requestedSubtitle,
                    playbackRevision = (previousReady?.playbackRevision ?: -1L) + 1L,
                    serverNotice = serverNotice,
                    // Told once an episode, not again each time its server or quality changes
                    downloadProblem = if (previousReady == null || changingEpisode != null) {
                        result.downloadProblem
                    } else {
                        previousReady.downloadProblem
                    },
                )
            }
            is ResolveVideoStream.Result.Error -> {
                if (changingEpisode != null && previousReady != null) {
                    previousReady.copy(
                        episodeChange = EpisodeChange.Failed(
                            episodeId = changingEpisode.episodeId,
                            visibleEntryId = changingEpisode.visibleEntryId,
                            ownerEntryId = changingEpisode.ownerEntryId,
                            episodeName = changingEpisode.episodeName,
                            problem = problemOf(result.reason, changingEpisode.episodeId),
                            webView = episodeWebView(changingEpisode.episodeId),
                            choices = result.playbackData?.takeIf { it.sourceChoice() != null },
                            failedServerKeys = failedServerKeys(result),
                        ),
                    )
                } else if (!showLoading && previousReady != null) {
                    val attempted = targetSelection ?: previousReady.playback.persistedSourceSelection
                    previousReady.copy(
                        playback = previousReady.playback.copy(preview = VideoPlaybackPreviewState()),
                        isSourceSwitching = false,
                        switchFailure = VideoSwitchFailure(
                            problem = problemOf(result.reason, chapterId),
                            selection = attempted,
                            target = switchTarget(
                                listed = previousReady.playback.playbackData,
                                playing = previousReady.playback.sourceSelection,
                                attempted = attempted,
                            ),
                        ),
                    )
                } else {
                    State.Error(
                        problem = problemOf(result.reason, chapterId),
                        title = loadingState.title,
                        memberTitle = loadingState.memberTitle,
                        episodeName = loadingState.episodeName,
                        episodeNumber = loadingState.episodeNumber,
                        webView = episodeWebView(chapterId),
                        choices = result.playbackData?.takeIf { it.sourceChoice() != null },
                        failedServerKeys = failedServerKeys(result),
                        action = problemAction(result.reason),
                    )
                }
            }
        }

        // The lookups above catch their own failures, cancellation included, so a request stopped meanwhile ends here
        // instead of overwriting what replaced it.
        currentCoroutineContext().ensureActive()
        mutableState.value = outcome
        if (result is ResolveVideoStream.Result.Success) changingEpisode?.arrive()

        val current = mutableState.value
        // An episode that couldn't be opened leaves the one on screen counting where it was.
        if (current is State.Ready && current.episodeChange !is EpisodeChange.Failed) {
            val session = playbackSession?.takeIf { !initial }
                ?: VideoPlaybackSession(
                    current.ownerEntryId,
                    current.chapterId,
                    current.chapterResourceKey,
                    activitySession,
                )
            session.restore(current.playbackStateByChapterId[current.chapterId])
            session.restore(current.resumePositionMs)
            playbackSession = session
        }
    }

    private suspend fun resolveEpisodeDrawerData(
        entry: Entry,
        ownerEntry: Entry,
        playingEpisodeId: Long,
    ): EpisodeDrawerData {
        val effectiveEntry = if (bypassMerge) ownerEntry else entry
        val merged = getEntryWithChapters.awaitMerged(effectiveEntry, bypassMerge = bypassMerge)
        val allEpisodes = merged.chapters
        // Episodes of excluded scanlators are left out, as the manga reader leaves their chapters out, except the one
        // playing, which may have been opened directly
        val shownEpisodeIds = getEntryWithChapters
            .awaitChapters(effectiveEntry, bypassMerge = bypassMerge, leaveOutHidden = true)
            .mapTo(hashSetOf(), EntryChapter::id)
        val episodes = allEpisodes.filter { it.id in shownEpisodeIds || it.id == playingEpisodeId }
        val memberIds = episodes.map(EntryChapter::entryId).distinct()
        val fallbackEntries = mapOf(entry.id to entry, ownerEntry.id to ownerEntry)
        val memberEntries = memberIds.associateWith { memberId ->
            runCatching { entryRepository.getEntryById(memberId) }.getOrNull() ?: fallbackEntries[memberId]
        }
        val memberTitleById = memberEntries.mapValues { (_, member) ->
            member?.let { entryMergeNavigationFeature.ownTitle(it) }.orEmpty()
        }
        val memberSourceNameById = memberEntries.values.filterNotNull()
            .takeIf { members -> members.distinctBy(Entry::source).size > 1 }
            .orEmpty()
            .associate { it.id to sourceNames.of(it) }
        val playbackStateByEpisodeId = memberIds
            .flatMap { memberId -> entryProgressRepository.getByEntryId(memberId) }
            .mapNotNull { state -> state.chapterId?.let { it to state } }
            .toMap()
        val filters = EntryChapterFilters(effectiveEntry, libraryPreferences.downloadedOnly.get())
        val downloadedEpisodeIds = if (filters.downloaded != TriState.DISABLED) {
            downloadedEpisodeIds(episodes, memberEntries)
        } else {
            emptySet()
        }
        val reading = episodes.find { it.id == playingEpisodeId }
            ?.let { merged.viewing(effectiveEntry, it) }
            ?: MergedReading(merged.kind, readingMemberId = null)
        val shownEpisodeIdsByFilters = filters.shownIds(episodes, reading) { it.id in downloadedEpisodeIds }

        return EpisodeDrawerData(
            entry = entry,
            chapters = episodes,
            allChapters = allEpisodes,
            memberIds = memberIds,
            memberTitleById = memberTitleById,
            memberSourceNameById = memberSourceNameById,
            playbackStateByChapterId = playbackStateByEpisodeId,
            isShown = { episode -> episode.id in shownEpisodeIdsByFilters },
            chapterGroups = memberIds.flatMap { entryChapterGroupRepository.getByEntryId(it) },
            reading = reading,
        )
    }

    private fun downloadedEpisodeIds(episodes: List<EntryChapter>, memberEntries: Map<Long, Entry?>): Set<Long> {
        return episodes.groupBy(EntryChapter::entryId).flatMapTo(hashSetOf()) { (memberId, memberEpisodes) ->
            val member = memberEntries[memberId] ?: return@flatMapTo emptyList()
            downloadRuntime.statuses(member, memberEpisodes).orEmpty()
                .filterValues { it.state.isOnDevice }
                .keys
        }
    }

    /**
     * Opens another episode over the one on screen, which plays on until the new one is ready. Nothing else is asked
     * of the source meanwhile: another request is turned away until this one plays, fails or is cancelled.
     */
    private fun changeEpisode(
        targetEpisodeId: Long,
        targetVisibleEntryId: Long = visibleEntryId,
        targetOwnerEntryId: Long = ownerEntryId,
        selection: PlaybackSelection? = null,
        pickedFrom: PlaybackSelection? = null,
        fallback: ServerFallback = ServerFallback(),
        explicitStreamPick: Boolean = false,
        pickedQuality: VideoAdaptiveQualityPreference? = null,
    ) {
        val current = settledReady() ?: return
        applySelectionJob?.cancel()
        previewSelectionJob?.cancel()
        nextChapterPreloadJob?.cancel()
        if (nextChapterPreload?.key?.chapterId != targetEpisodeId) {
            nextChapterPreload = null
        }
        clearSelectionResultCache(preserveNextEpisodeId = targetEpisodeId)
        serverFallback = fallback
        val listedName = current.allChapters.firstOrNull { it.id == targetEpisodeId }?.name.orEmpty()
        // Shown before the source is asked, so every control sees the change from the tap on.
        mutableState.value = current.copy(
            episodeChange = EpisodeChange.Loading(targetEpisodeId, listedName),
            switchFailure = null,
            isSourceSwitching = false,
            playback = current.playback.copy(preview = VideoPlaybackPreviewState()),
        )
        episodeChangeJob = viewModelScope.launch {
            val targetChapter = entryChapterRepository.getChapterById(targetEpisodeId)
            selection?.let { saveQualityPick(targetChapter?.entryId ?: targetOwnerEntryId, it, pickedQuality) }
            resolvePlayback(
                selection = selection,
                pickedFrom = pickedFrom,
                initial = true,
                changingEpisode = PendingEpisodeChange(
                    episodeId = targetEpisodeId,
                    visibleEntryId = targetVisibleEntryId,
                    ownerEntryId = targetChapter?.entryId ?: targetOwnerEntryId,
                    episodeName = targetChapter?.name ?: listedName,
                ),
                explicitStreamPick = explicitStreamPick,
            )
        }
    }

    /** Stops opening another episode; the one on screen plays on as if none had been asked for. */
    fun cancelEpisodeChange() {
        val current = mutableState.value as? State.Ready ?: return
        if (current.episodeChange !is EpisodeChange.Loading) return
        episodeChangeJob?.cancel()
        mutableState.value = current.copy(episodeChange = null)
    }

    /** Opens again what failed until the person gave its source what it needed. */
    fun retryAfterFix() {
        when (val current = mutableState.value) {
            is State.Error -> retry()
            is State.Ready -> when {
                current.episodeChange is EpisodeChange.Failed -> retryEpisodeChange()
                current.switchFailure != null -> {
                    retrySwitch()
                    dismissSwitchFailure()
                }
            }
            is State.Loading -> Unit
        }
    }

    fun retryEpisodeChange() {
        val failed = failedEpisodeChange() ?: return
        changeEpisode(failed.episodeId, failed.visibleEntryId, failed.ownerEntryId)
    }

    /** Opens the episode that couldn't be opened again with [selection], picked from what its source listed. */
    fun retryEpisodeChangeWith(selection: PlaybackSelection) {
        val failed = failedEpisodeChange() ?: return
        val listed = failed.choices?.selection ?: return
        val fallback = if (selection.dubKey == listed.dubKey) {
            ServerFallback(tried = failed.failedServerKeys, explicitPick = selection.serverKey != listed.serverKey)
        } else {
            ServerFallback()
        }
        changeEpisode(
            targetEpisodeId = failed.episodeId,
            targetVisibleEntryId = failed.visibleEntryId,
            targetOwnerEntryId = failed.ownerEntryId,
            selection = selection,
            pickedFrom = listed,
            fallback = fallback,
            explicitStreamPick = selection.streamKey != null && selection.streamKey != listed.streamKey,
            pickedQuality = failed.choices.pickedQuality(from = listed, picked = selection),
        )
    }

    fun dismissEpisodeChange() {
        val current = mutableState.value as? State.Ready ?: return
        if (current.episodeChange !is EpisodeChange.Failed) return
        mutableState.value = current.copy(episodeChange = null)
    }

    private suspend fun episodeWebView(episodeId: Long): EntryChildWebViewResolution.Available? {
        val (chapter, owner) = episodeWithOwner(episodeId) ?: return null
        return webViewFeature.resolveChild(owner, chapter) as? EntryChildWebViewResolution.Available
    }

    /** [reason]'s problem, with what the source needs of the person before it answers. */
    private suspend fun problemOf(reason: ResolveVideoStream.Reason, episodeId: Long): VideoPlayerProblem {
        val problem = reason.toProblem()
        val (_, owner) = episodeWithOwner(episodeId) ?: return problem
        return when (reason) {
            ResolveVideoStream.Reason.SourceNotFound -> problem.copy(missingSource = missingSources.of(owner))
            is ResolveVideoStream.Reason.StreamFetchFailed -> problem.copy(
                fix = sourceErrors.fix(reason.cause, owner.source),
                // It names the file at fault, where an extension's errors are for its developer
                sourceMessage = reason.cause.message.takeIf { owner.source == LOCAL_SOURCE_ID },
            )
            // Its settings may offer a stream in place of a torrent
            ResolveVideoStream.Reason.TorrentOnly -> problem.copy(
                fix = SourceFix.Settings(owner.source).takeIf {
                    sourceSettingsFeature.resolve(it.sourceId) is EntrySourceSettingsResolution.Available
                },
            )
            else -> problem
        }
    }

    /** Waits until the episode's file is on this device, where only the sync server has it. Returns why it isn't. */
    private suspend fun bringFile(
        episodeId: Long,
        consent: ChapterDownloadConsent,
        onArrival: (ChapterArrival) -> Unit,
    ): ResolveVideoStream.Result.Error? {
        val (episode, owner) = episodeWithOwner(episodeId) ?: return null
        val explanation = try {
            chapterArrivals.await(owner, episode, consent, onArrival)
            return null
        } catch (e: ChapterDownloadNeededException) {
            e.explanation
        } catch (e: ServerFileException) {
            e.problem.message
        }
        return ResolveVideoStream.Result.Error(ResolveVideoStream.Reason.FileNotHere(explanation))
    }

    private fun showArrival(arrival: ChapterArrival) = mutableState.update { current ->
        val change = (current as? State.Ready)?.episodeChange
        when {
            current is State.Loading -> current.copy(step = LoadingStep.Downloading(arrival))
            current is State.Ready && change is EpisodeChange.Loading ->
                current.copy(episodeChange = change.copy(arrival = arrival))
            else -> current
        }
    }

    private fun showAskingSource() {
        val step = loadingSourceName?.let(LoadingStep::AskingSource) ?: return
        mutableState.update { current -> (current as? State.Loading)?.copy(step = step) ?: current }
    }

    private suspend fun episodeWithOwner(episodeId: Long): Pair<EntryChapter, Entry>? {
        val chapter = runCatching { entryChapterRepository.getChapterById(episodeId) }.getOrNull() ?: return null
        val owner = runCatching { entryRepository.getEntryById(chapter.entryId) }.getOrNull() ?: return null
        return chapter to owner
    }

    private fun saveEpisodeIds() {
        savedState[VIDEO_ID_KEY] = visibleEntryId
        savedState[OWNER_VIDEO_ID_KEY] = ownerEntryId
        savedState[EPISODE_ID_KEY] = chapterId
    }

    /**
     * An episode being opened over the one still playing. The player's own ids stay on the episode on screen until
     * this one [arrive]s, so a failure or cancel has nothing to put back and the saved ids never name an episode that
     * isn't playing.
     */
    private inner class PendingEpisodeChange(
        val episodeId: Long,
        val visibleEntryId: Long,
        val ownerEntryId: Long,
        val episodeName: String,
    ) {
        fun arrive() {
            this@VideoPlayerViewModel.visibleEntryId = visibleEntryId
            this@VideoPlayerViewModel.ownerEntryId = ownerEntryId
            chapterId = episodeId
            saveEpisodeIds()
        }
    }

    private suspend fun buildReadyState(
        result: ResolveVideoStream.Result.Success,
        preservePositionMs: Long?,
        preview: VideoPlaybackPreviewState,
        isSourceSwitching: Boolean,
        requestedSubtitle: VideoPlayerSubtitleSelection? = null,
        playbackRevision: Long,
        serverNotice: ServerFallbackNotice? = null,
        downloadProblem: ResolveVideoStream.DownloadProblem? = null,
    ): State.Ready {
        val episodeDrawerData = resolveEpisodeDrawerData(
            entry = result.visibleEntry,
            ownerEntry = result.ownerEntry,
            playingEpisodeId = result.chapter.id,
        )
        val savedProgress = entryProgressRepository.get(
            result.ownerEntry.id,
            "",
            result.chapter.progressResourceKey,
        ).takeIf { preservePositionMs == null }
        val savedPlaceMs = savedProgress?.placeIn(episodeDrawerData.playbackStateByChapterId.values) ?: 0L
        val effectiveEntry = if (bypassMerge) result.ownerEntry else result.visibleEntry
        val now = Clock.System.now().toEpochMilliseconds()
        val childWindow = episodeDrawerData.chapters
            .episodeWindow(
                effectiveEntry,
                result.chapter.id,
                episodeDrawerData.isShown,
                episodeDrawerData.reading,
                now = now,
            )
            ?: EntryChildWindow(current = result.chapter)
        val episodeDisplay = buildVideoPlayerEpisodeDisplayData(
            entry = episodeDrawerData.entry,
            chapters = episodeDrawerData.chapters,
            memberIds = episodeDrawerData.memberIds,
            memberTitleById = episodeDrawerData.memberTitleById,
            memberSourceNameById = episodeDrawerData.memberSourceNameById,
            playbackStates = episodeDrawerData.playbackStateByChapterId.values.toList(),
            playingEpisodeId = result.chapter.id,
            isShown = episodeDrawerData.isShown,
            chapterGroups = episodeDrawerData.chapterGroups,
            allChapters = episodeDrawerData.allChapters,
            childListFeature = childListFeature,
            reading = episodeDrawerData.reading,
            now = now,
        )
        // A preloaded episode read the title's preferences before the latest framing was saved.
        val pictureFraming = (mutableState.value as? State.Ready)
            ?.takeIf { it.visibleEntryId == result.visibleEntry.id }
            ?.playback
            ?.pictureFraming
            ?: savedPictureFraming(result)
        val heading = headingTitles(visible = result.visibleEntry, member = result.ownerEntry)
        val stream = result.stream.withAdded(
            addedSubtitles.current(result.chapter.id).map(AddedSubtitleTrack::subtitle),
        )
        val playback = buildPlaybackUiState(result.playbackData, stream, result.preferences, result.downloaded)
            .copy(
                currentSubtitle = requestedSubtitle
                    ?.let { resolveSourceSubtitleSelection(it, stream.subtitles) }
                    ?: resolvePersistedSubtitleSelection(result.preferences.subtitleKey, stream.subtitles),
            )
            .copy(preview = preview, currentAudioTrackKey = sessionAudioTrackKey, pictureFraming = pictureFraming)
        val childWebView = when (val resolution = webViewFeature.resolveChild(result.ownerEntry, result.chapter)) {
            is EntryChildWebViewResolution.Available -> resolution
            is EntryChildWebViewResolution.Failed -> {
                logcat(LogPriority.ERROR, resolution.cause) { "Failed to resolve episode WebView URL" }
                null
            }
            else -> null
        }
        // Loaded before the player starts, which plays a series that upscales in mpv
        val picture = (mutableState.value as? State.Ready)?.picture
            ?.takeIf { it.preset.entryId == result.visibleEntry.id }
            ?: pictureEnhancement.settings(result.visibleEntry.id)
        return State.Ready(
            visibleEntryId = result.visibleEntry.id,
            ownerEntryId = result.ownerEntry.id,
            chapterId = result.chapter.id,
            chapterResourceKey = result.chapter.progressResourceKey,
            childWindow = childWindow,
            entry = episodeDrawerData.entry,
            allChapters = episodeDrawerData.chapters,
            memberIds = episodeDrawerData.memberIds,
            reading = episodeDrawerData.reading,
            memberTitleById = episodeDrawerData.memberTitleById,
            playbackStateByChapterId = episodeDrawerData.playbackStateByChapterId,
            chapterListItems = episodeDisplay.chapterListItems,
            playingGroupId = episodeDisplay.playingGroupId,
            sourceAvailable = true,
            childWebView = childWebView,
            entryTitle = heading.title.orEmpty(),
            memberTitle = heading.memberTitle,
            episodeName = result.chapter.name.takeIf { singleTitle.title.value == null },
            streamLabel = playback.currentStreamLabel,
            streamUrl = playback.currentStream.resolvedRequest.url,
            stream = playback.currentStream,
            streamSource = result.source,
            playback = playback,
            picture = picture,
            resumePositionMs = preservePositionMs ?: savedPlaceMs,
            watchedPlaceMs = savedPlaceMs.takeIf { it > 0L && savedProgress?.completed == true },
            isSourceSwitching = isSourceSwitching,
            playbackRevision = playbackRevision,
            engineRun = sessionEngineRun
                ?.takeIf { result.preferences.playerEngine == null }
                ?.copy(failures = emptyList()),
            serverNotice = serverNotice,
            downloadProblem = downloadProblem,
        )
    }

    /**
     * What the heading names: the entry the library shows, so a merged entry's series rather than its member, and the
     * member when its title differs. Played on its own, outside the merge, the member is the title.
     */
    private suspend fun headingTitles(visible: Entry?, member: Entry?): HeadingTitles {
        val title = (if (bypassMerge) member else visible ?: member)?.displayTitle
        val memberTitle = member?.let { if (bypassMerge) it.displayTitle else entryMergeNavigationFeature.ownTitle(it) }
        return HeadingTitles(title = title, memberTitle = memberTitle?.takeIf { it != title })
    }

    private data class HeadingTitles(val title: String?, val memberTitle: String?)

    // The framing is the entry the library shows, so a merged entry's members share it.
    private suspend fun savedPictureFraming(result: ResolveVideoStream.Result.Success): PictureFraming {
        if (result.visibleEntry.id == result.ownerEntry.id) return result.preferences.pictureFraming
        return playbackPreferencesRepository.getByEntryId(result.visibleEntry.id)?.pictureFraming ?: PictureFraming.Fit
    }

    private fun buildPlaybackUiState(
        playbackData: PlaybackDescriptor,
        currentStream: VideoStream,
        savedPreferences: PlaybackPreferences,
        downloaded: Boolean,
    ): VideoPlaybackUiState {
        val streamOptions = playbackData.streams
            .map { stream ->
                VideoPlaybackOption(
                    key = streamChoiceKey(stream),
                    label = streamDisplayLabel(stream),
                )
            }

        return VideoPlaybackUiState(
            sourceSelection = playbackData.selection.copy(
                streamKey = streamChoiceKey(currentStream),
            ),
            preferredSourceQualityKey = savedPreferences.sourceQualityKey,
            sessionPlaybackSpeed = sessionPlaybackSpeed,
            currentStream = currentStream,
            currentStreamLabel = streamDisplayLabel(currentStream),
            streamOptions = streamOptions,
            playbackData = playbackData,
            currentAdaptiveQuality = savedPreferences.toAdaptiveQualityPreference(),
            ownSubtitleLook = savedPreferences.ownSubtitleLook(),
            subtitleDefault = playerPreferences.subtitleDefault(),
            engineOverride = savedPreferences.playerEngine,
            mpvHintShown = savedPreferences.mpvHintShown,
            downloaded = downloaded,
        )
    }

    private fun cachedSelectionResult(
        episodeId: Long,
        selection: PlaybackSelection,
    ): ResolveVideoStream.Result.Success? {
        return selectionResultCache[SelectionCacheKey(chapterId = episodeId, selection = selection.normalized())]
    }

    private fun cacheSelectionResult(
        episodeId: Long,
        selection: PlaybackSelection,
        result: ResolveVideoStream.Result.Success,
    ) {
        selectionResultCache[SelectionCacheKey(chapterId = episodeId, selection = selection.normalized())] = result
        trimSelectionResultCache()
    }

    private fun trimSelectionResultCache() {
        while (selectionResultCache.size > SELECTION_CACHE_LIMIT) {
            val firstKey = selectionResultCache.entries.firstOrNull()?.key ?: break
            selectionResultCache.remove(firstKey)
        }
    }

    private fun clearSelectionResultCache(preserveNextEpisodeId: Long? = null) {
        if (preserveNextEpisodeId == null) {
            selectionResultCache.clear()
            return
        }

        val preservedEntries = selectionResultCache.filterKeys { it.chapterId == preserveNextEpisodeId }
        selectionResultCache.clear()
        selectionResultCache.putAll(preservedEntries)
    }

    private fun consumeMatchingPreload(
        visibleEntryId: Long,
        ownerEntryId: Long,
        chapterId: Long,
        selection: PlaybackSelection?,
    ): ResolveVideoStream.Result.Success? {
        val preload = nextChapterPreload ?: return null
        if (!preload.isFresh(now())) {
            nextChapterPreload = null
            return null
        }
        val selectionKey = selection?.normalized() ?: preload.key.selection
        return preload
            .takeIf {
                it.key.visibleChapterId == visibleEntryId &&
                    it.key.ownerChapterId == ownerEntryId &&
                    it.key.chapterId == chapterId &&
                    it.key.selection == selectionKey
            }
            ?.also {
                nextChapterPreload = null
            }
            ?.result
    }

    // Each save changes some of the title's preferences and keeps the rest, so saves made at once mustn't interleave.
    private suspend fun updatePlaybackPreferences(entryId: Long, update: (PlaybackPreferences) -> PlaybackPreferences) {
        preferencesMutex.withLock {
            val existingPreferences = playbackPreferencesRepository.getByEntryId(entryId)
                ?: defaultPlaybackPreferences(entryId)
            val updatedPreferences = update(existingPreferences)
            // Each new player confirms its selection again, mostly unchanged.
            if (updatedPreferences == existingPreferences) return
            playbackPreferencesRepository.upsert(updatedPreferences.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    private fun defaultPlaybackPreferences(entryId: Long): PlaybackPreferences {
        return PlaybackPreferences(
            entryId = entryId,
            dubKey = null,
            streamKey = null,
            sourceQualityKey = null,
            subtitleKey = null,
            playerQualityMode = PlayerQualityMode.AUTO,
            playerQualityHeight = null,
            updatedAt = 0L,
        )
    }

    sealed interface State {
        /**
         * [title] and [episodeName] are null until the episode being opened has been read, the second for good when
         * the title is always one episode, and [episodeNumber] is negative while unknown, as an [EntryChapter]'s is.
         * [step] says what the player waits for; once the source has listed them, [choices] are its other dubs, servers, streams and
         * qualities, which the viewer may switch to instead of waiting, and [failedServerKeys] the servers that
         * failed so far.
         */
        data class Loading(
            val title: String? = null,
            val memberTitle: String? = null,
            val episodeName: String? = null,
            val episodeNumber: String? = null,
            val step: LoadingStep? = null,
            val choices: PlaybackDescriptor? = null,
            val failedServerKeys: Set<String> = emptySet(),
            val preview: VideoPlaybackPreviewState = VideoPlaybackPreviewState(),
        ) : State

        data class Ready(
            val visibleEntryId: Long,
            val ownerEntryId: Long,
            val chapterId: Long,
            val chapterResourceKey: String,
            val childWindow: EntryChildWindow<EntryChapter>,
            val entry: Entry,
            val allChapters: List<EntryChapter>,
            val memberIds: List<Long>,
            /** How the merge's titles are read on from the playing episode. */
            val reading: MergedReading,
            val memberTitleById: Map<Long, String>,
            val playbackStateByChapterId: Map<Long, EntryProgressState>,
            val chapterListItems: List<VideoPlayerEpisodeListEntry>,
            /** The group the playing episode is listed in; null when the entry no longer lists it. */
            val playingGroupId: ChapterGroupId?,
            val sourceAvailable: Boolean,
            val childWebView: EntryChildWebViewResolution.Available?,
            val entryTitle: String,
            /** The merged member the episode comes from, when its title isn't [entryTitle]. */
            val memberTitle: String?,
            /** Null for a title that is always one episode, whose only episode has no name worth showing. */
            val episodeName: String?,
            val streamLabel: String,
            val streamUrl: String,
            val stream: VideoStream,
            /** The source instance [stream] came from; null for a downloaded file. */
            val streamSource: UnifiedSource?,
            val playback: VideoPlaybackUiState,
            /** The series' upscaling, scaling filter and sharpening. */
            val picture: PictureEnhancementBindings,
            val resumePositionMs: Long,
            /** Where an episode that counts as watched already went on from, null for any other start. */
            val watchedPlaceMs: Long?,
            val isSourceSwitching: Boolean = false,
            val playbackRevision: Long = 0L,
            val episodeChange: EpisodeChange? = null,
            /** The engine a new player uses, once Auto or the viewer moved away from the title's start choice. */
            val engineRun: VideoPlayerEngineRun? = null,
            /** Set when the player moved to this server by itself after another one failed. */
            val serverNotice: ServerFallbackNotice? = null,
            /** What is wrong with the episode's download, until the viewer was told. */
            val downloadProblem: ResolveVideoStream.DownloadProblem? = null,
            /** A switch or retry that failed, which the episode played on through. */
            val switchFailure: VideoSwitchFailure? = null,
        ) : State {
            val previousChapterId: Long?
                get() = childWindow.previous?.id

            val nextChapterId: Long?
                get() = childWindow.next?.id

            /** Previous and Next wait while another episode opens, so they never start a second request. */
            val canPlayPrevious: Boolean
                get() = previousChapterId != null && episodeChange !is EpisodeChange.Loading

            val canPlayNext: Boolean
                get() = nextChapterId != null && episodeChange !is EpisodeChange.Loading

            /** Whether there are other episodes to list, which a title that is always one episode never has. */
            val listsEpisodes: Boolean
                get() = episodeName != null
        }

        /**
         * An episode that couldn't open. [choices] are the dubs, servers, streams and qualities the source listed
         * before it failed, when it offers others; [failedServerKeys] are the servers it failed on; [action] is where
         * the problem is fixed outside the player.
         */
        data class Error(
            val problem: VideoPlayerProblem,
            val title: String?,
            val memberTitle: String?,
            val episodeName: String?,
            /** Negative while unknown, as an [EntryChapter]'s is. */
            val episodeNumber: String?,
            val webView: EntryChildWebViewResolution.Available?,
            val choices: PlaybackDescriptor? = null,
            val failedServerKeys: Set<String> = emptySet(),
            val action: VideoProblemAction? = null,
            val preview: VideoPlaybackPreviewState = VideoPlaybackPreviewState(),
        ) : State
    }

    /** What opening an episode waits for. */
    sealed interface LoadingStep {
        data class AskingSource(val sourceName: String) : LoadingStep

        /** The episode's file comes from the sync server. */
        data class Downloading(val arrival: ChapterArrival) : LoadingStep

        /** [server] is null when the source lists none. */
        data class Opening(val server: String?) : LoadingStep

        /** Opening a download, or a file of the local source. */
        data object OpeningFile : LoadingStep

        /** Opening the server fallback moved to after the one before failed. */
        data class FallingBack(val notice: ServerFallbackNotice) : LoadingStep

        companion object {
            /** Opening a stream of [playbackData] that [source] listed; null for a downloaded file. */
            fun opening(source: UnifiedSource?, playbackData: PlaybackDescriptor): LoadingStep =
                if (source == null || source.id == LOCAL_SOURCE_ID) {
                    OpeningFile
                } else {
                    Opening(server = playingServer(playbackData)?.label)
                }
        }
    }

    /** Another episode being opened, or one that couldn't be, over the episode still on screen. */
    sealed interface EpisodeChange {
        val episodeName: String

        /** [arrival] is how far the episode's file has come, while it comes from the sync server. */
        data class Loading(
            val episodeId: Long,
            override val episodeName: String,
            val arrival: ChapterArrival? = null,
        ) : EpisodeChange

        /**
         * [choices] are the dubs, servers, streams and qualities the episode's source listed before it failed, when
         * it offers others, and [failedServerKeys] the servers it failed on.
         */
        data class Failed(
            val episodeId: Long,
            val visibleEntryId: Long,
            val ownerEntryId: Long,
            override val episodeName: String,
            val problem: VideoPlayerProblem,
            val webView: EntryChildWebViewResolution.Available?,
            val choices: PlaybackDescriptor? = null,
            val failedServerKeys: Set<String> = emptySet(),
            val preview: VideoPlaybackPreviewState = VideoPlaybackPreviewState(),
        ) : EpisodeChange
    }

    companion object {
        private const val VIDEO_ID_KEY = "video_id"
        private const val OWNER_VIDEO_ID_KEY = "owner_video_id"
        private const val EPISODE_ID_KEY = "episode_id"
        private const val BYPASS_MERGE_KEY = "bypass_merge"
        private const val START_POSITION_TAKEN_KEY = "start_position_taken"

        // In hundredths since speeds took any step; a speed saved as a multiplier before then isn't read back
        private const val SESSION_PLAYBACK_SPEED_KEY = "session_playback_speed_hundredths"
        private const val INVALID_ID = -1L
        private const val SELECTION_CACHE_LIMIT = 12
    }
}

private data class EpisodeDrawerData(
    val entry: Entry,
    val chapters: List<EntryChapter>,
    /** Also the episodes of excluded scanlators, which tell a group with no episodes yet from a hidden one. */
    val allChapters: List<EntryChapter>,
    val memberIds: List<Long>,
    val memberTitleById: Map<Long, String>,
    val memberSourceNameById: Map<Long, String>,
    val playbackStateByChapterId: Map<Long, EntryProgressState>,
    /** Whether the entry's chapter filters keep an episode in its list. */
    val isShown: (EntryChapter) -> Boolean,
    val chapterGroups: List<EntryChapterGroup>,
    val reading: MergedReading,
)

private data class ServerFallbackRetry(val selection: PlaybackSelection, val notice: ServerFallbackNotice)

private data class SelectionCacheKey(
    val chapterId: Long,
    val selection: PlaybackSelection,
)

private data class PreloadedEpisode(
    val key: PreloadedChapterKey,
    val result: ResolveVideoStream.Result.Success,
    val createdAtMillis: Long,
)

private fun PreloadedEpisode.isFresh(now: Long): Boolean {
    return now - createdAtMillis <= PRELOAD_MAX_AGE_MS
}

private data class PreloadedChapterKey(
    val visibleChapterId: Long,
    val ownerChapterId: Long,
    val chapterId: Long,
    val selection: PlaybackSelection,
)

private fun ResolveVideoStream.Result.Success.toPreview(selection: PlaybackSelection) = VideoPlaybackPreviewState(
    selection = selection,
    playbackData = playbackData,
    subtitles = stream.subtitles,
)

private fun PlaybackSelection.normalized(): PlaybackSelection {
    return copy(streamKey = null)
}

/** [this] with [added], the episode's added subtitles, after its own in place of the ones added before. */
private fun VideoStream.withAdded(added: List<VideoSubtitle>): VideoStream =
    copy(subtitles = subtitles.filterNot(VideoSubtitle::isAdded) + added)
