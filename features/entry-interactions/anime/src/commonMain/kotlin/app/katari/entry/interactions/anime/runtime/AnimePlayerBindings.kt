package app.katari.entry.interactions.anime.runtime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.anime.addedsubtitle.AddedSubtitles
import app.katari.entry.interactions.anime.addedsubtitle.PrivateAddedSubtitleFiles
import app.katari.entry.interactions.anime.download.AnimeDownloadCache
import app.katari.entry.interactions.anime.introtimes.aniskip.AniSkipLookup
import app.katari.entry.interactions.anime.introtimes.introdb.IntroDbTimes
import app.katari.entry.interactions.anime.introtimes.theintrodb.MediaTimesLookup
import app.katari.entry.interactions.anime.introtimes.theintrodb.TheIntroDbTimes
import app.katari.entry.interactions.anime.media.session.AnimeMediaSessionProcessor
import app.katari.entry.interactions.anime.mediamatch.MediaMatchEpisodeReader
import app.katari.entry.interactions.anime.mediamatch.MediaMatchLookup
import app.katari.entry.interactions.anime.navigation.AnimeOpenProcessor
import app.katari.entry.interactions.anime.onlinesubtitle.SubtitleTargetLookup
import app.katari.entry.interactions.anime.stream.StreamTypeProbe
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.download.EntryDownloadActionFeature
import app.katari.entry.interactions.download.EntryDownloadRuntimeFeature
import app.katari.entry.interactions.media.EntryMediaSessionProcessor
import app.katari.entry.interactions.media.handoff.EntryProgressOffers
import app.katari.entry.interactions.media.session.EntryMediaSessionEventSink
import app.katari.entry.interactions.merge.EntryMergeNavigationFeature
import app.katari.entry.interactions.navigation.EntryOpenProcessor
import app.katari.entry.interactions.player.AddedSubtitleFiles
import app.katari.entry.interactions.player.AnimePlayer
import app.katari.entry.interactions.player.AnimePlayerDestination
import app.katari.entry.interactions.runtime.EntryTypeKey
import app.katari.entry.interactions.runtime.usage.ReadingSessionReports
import app.katari.entry.interactions.settings.AnimePlayerPreferences
import app.katari.entry.interactions.settings.DefaultSubtitleLookPage
import app.katari.entry.interactions.source.EntryChildUnlocking
import app.katari.entry.interactions.source.EntrySourceSettingsFeature
import app.katari.entry.interactions.source.EntryWebViewFeature
import app.katari.entry.interactions.viewer.arrival.ChapterArrivals
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSources
import app.katari.entry.interactions.viewer.single.ViewedSingleTitles
import app.katari.subtitlesearch.api.SubtitleSearch
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.video.player.AnimePlayerBasePreferences
import eu.kanade.tachiyomi.ui.video.player.ResolveVideoStream
import eu.kanade.tachiyomi.ui.video.player.VideoPlayerViewModel
import eu.kanade.tachiyomi.ui.video.player.VideoStreamResolver
import eu.kanade.tachiyomi.ui.video.player.picture.VideoPictureEnhancement
import eu.kanade.tachiyomi.ui.video.player.settings.VideoSubtitleDefaultLookPage
import eu.kanade.tachiyomi.ui.video.player.window.AnimePlayerHost
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.PreferredHeight
import tachiyomi.domain.entry.repository.ChapterGroupExpansionRepository
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.MergedMemberExpansionRepository
import tachiyomi.domain.entry.repository.PlaybackPreferencesRepository
import tachiyomi.domain.entry.repository.SubtitleTimingRepository
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.domain.source.service.SourceInfoNames
import tachiyomi.domain.source.service.SourceManager

/**
 * The video player's stream resolution, view model and media session events, alike on every platform; each platform
 * binds its engine. The view model is internal to this module, which a contributed class can't be, so its factory joins
 * the app's view model factories through this container.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object AnimePlayerBindings {
    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.ANIME)
    internal fun open(destination: AnimePlayerDestination): EntryOpenProcessor = AnimeOpenProcessor(destination)

    @Provides
    internal fun player(player: AnimePlayerHost): AnimePlayer = player

    @Provides
    @SingleIn(AppScope::class)
    internal fun resolveVideoStream(
        videoRepository: EntryRepository,
        entryChapterRepository: EntryChapterRepository,
        playbackPreferencesRepository: PlaybackPreferencesRepository,
        sourceManager: SourceManager,
        animeDownloadCache: AnimeDownloadCache,
        streamTypeProbe: StreamTypeProbe,
        networkConnectivity: NetworkConnectivity,
        animePlayerPreferences: AnimePlayerPreferences,
    ): ResolveVideoStream = ResolveVideoStream(
        videoRepository = videoRepository,
        entryChapterRepository = entryChapterRepository,
        playbackPreferencesRepository = playbackPreferencesRepository,
        videoSourceManager = sourceManager,
        animeDownloadCache = animeDownloadCache,
        streamTypeProbe = streamTypeProbe,
        isOnline = { networkConnectivity.current().hasNetwork },
        preferredHeight = { PreferredHeight.ofPlayerSetting(animePlayerPreferences.preferredQualityHeight.get()) },
    )

    // The sync client places added subtitles' files that arrive from other devices.
    @Provides
    internal fun addedSubtitleFiles(files: PrivateAddedSubtitleFiles): AddedSubtitleFiles = files

    @Provides
    internal fun videoStreamResolver(resolveVideoStream: ResolveVideoStream): VideoStreamResolver = resolveVideoStream

    @Provides
    @SingleIn(AppScope::class)
    internal fun basePreferences(preferenceStore: PreferenceStore): AnimePlayerBasePreferences =
        AnimePlayerBasePreferences(preferenceStore)

    @Provides
    internal fun defaultSubtitleLookPage(preferences: AnimePlayerPreferences): DefaultSubtitleLookPage =
        VideoSubtitleDefaultLookPage(preferences)

    @Provides
    @SingleIn(AppScope::class)
    internal fun mediaSession(sink: EntryMediaSessionEventSink): AnimeMediaSessionProcessor =
        AnimeMediaSessionProcessor(sink)

    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.ANIME)
    internal fun mediaSessionProcessor(processor: AnimeMediaSessionProcessor): EntryMediaSessionProcessor = processor

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(VideoPlayerViewModel::class)
    internal fun videoPlayerViewModelFactory(
        resolveVideoStream: VideoStreamResolver,
        playbackPreferencesRepository: PlaybackPreferencesRepository,
        entryChapterRepository: EntryChapterRepository,
        getEntryWithChapters: GetEntryWithChapters,
        entryMergeNavigationFeature: EntryMergeNavigationFeature,
        entryRepository: EntryRepository,
        sourceNames: SourceInfoNames,
        mergedMemberExpansionRepository: MergedMemberExpansionRepository,
        entryChapterGroupRepository: EntryChapterGroupRepository,
        chapterGroupExpansionRepository: ChapterGroupExpansionRepository,
        childListFeature: EntryChildListFeature,
        entryProgressRepository: EntryProgressRepository,
        mediaSession: AnimeMediaSessionProcessor,
        webViewFeature: EntryWebViewFeature,
        sourceErrors: SourceErrorMessages,
        missingSources: ViewedMissingSources,
        chapterArrivals: ChapterArrivals,
        childUnlocking: EntryChildUnlocking,
        sourceSettingsFeature: EntrySourceSettingsFeature,
        downloadRuntime: EntryDownloadRuntimeFeature,
        downloadActions: EntryDownloadActionFeature,
        libraryPreferences: LibraryPreferences,
        playerPreferences: AnimePlayerPreferences,
        pictureEnhancement: VideoPictureEnhancement,
        mediaMatchEpisodes: MediaMatchEpisodeReader,
        aniSkipLookup: AniSkipLookup,
        mediaMatches: MediaMatchLookup,
        mediaTimes: MediaTimesLookup,
        theIntroDbTimes: TheIntroDbTimes,
        introDbTimes: IntroDbTimes,
        progressOffers: EntryProgressOffers,
        subtitleTimings: SubtitleTimingRepository,
        addedSubtitles: AddedSubtitles,
        subtitleSearch: SubtitleSearch,
        subtitleTargets: SubtitleTargetLookup,
        readingSessionReports: ReadingSessionReports,
        singleTitles: ViewedSingleTitles,
        @AppCoroutineScope appScope: CoroutineScope,
    ): ViewModelAssistedFactory = object : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): ViewModel = VideoPlayerViewModel(
            savedState = extras.createSavedStateHandle(),
            resolveVideoStream = resolveVideoStream,
            playbackPreferencesRepository = playbackPreferencesRepository,
            entryChapterRepository = entryChapterRepository,
            getEntryWithChapters = getEntryWithChapters,
            entryMergeNavigationFeature = entryMergeNavigationFeature,
            entryRepository = entryRepository,
            sourceNames = sourceNames,
            mergedMemberExpansionRepository = mergedMemberExpansionRepository,
            entryChapterGroupRepository = entryChapterGroupRepository,
            chapterGroupExpansionRepository = chapterGroupExpansionRepository,
            childListFeature = childListFeature,
            entryProgressRepository = entryProgressRepository,
            mediaSession = mediaSession,
            webViewFeature = webViewFeature,
            sourceErrors = sourceErrors,
            missingSources = missingSources,
            chapterArrivals = chapterArrivals,
            childUnlocking = childUnlocking,
            sourceSettingsFeature = sourceSettingsFeature,
            downloadRuntime = downloadRuntime,
            downloadActions = downloadActions,
            libraryPreferences = libraryPreferences,
            playerPreferences = playerPreferences,
            pictureEnhancement = pictureEnhancement,
            mediaMatchEpisodes = mediaMatchEpisodes,
            aniSkipLookup = aniSkipLookup,
            mediaMatches = mediaMatches,
            mediaTimes = mediaTimes,
            theIntroDbTimes = theIntroDbTimes,
            introDbTimes = introDbTimes,
            progressOffers = progressOffers,
            subtitleTimings = subtitleTimings,
            addedSubtitles = addedSubtitles,
            subtitleSearch = subtitleSearch,
            subtitleTargets = subtitleTargets,
            sessionReport = readingSessionReports.start(EntryType.ANIME),
            singleTitles = singleTitles,
            persistenceScope = appScope,
        )
    }
}
