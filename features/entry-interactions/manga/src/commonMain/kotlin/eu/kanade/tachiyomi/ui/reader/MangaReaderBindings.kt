package eu.kanade.tachiyomi.ui.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import app.katari.core.archive.ArchiveOpener
import app.katari.core.metro.AppCoroutineScope
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.PowerSource
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.manga.download.DownloadCache
import app.katari.entry.interactions.manga.download.DownloadManager
import app.katari.entry.interactions.manga.download.DownloadProvider
import app.katari.entry.interactions.manga.enhancement.artifact.MangaChapterEnhancementStore
import app.katari.entry.interactions.manga.media.session.MangaMediaSessionProcessor
import app.katari.entry.interactions.manga.page.MangaPageStore
import app.katari.entry.interactions.manga.page.acquisition.MangaPageAcquisitionCoordinator
import app.katari.entry.interactions.manga.reader.music.ReaderMusicFocus
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslationStore
import app.katari.entry.interactions.media.handoff.EntryProgressOffers
import app.katari.entry.interactions.newchapters.EntryNewChaptersFeature
import app.katari.entry.interactions.reader.image.export.ReaderImageExport
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.runtime.usage.ReadingSessionReports
import app.katari.entry.interactions.source.EntryChildUnlocking
import app.katari.entry.interactions.source.EntryWebViewFeature
import app.katari.entry.interactions.state.EntryBookmarkFeature
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSources
import app.katari.entry.interactions.viewer.single.ViewedSingleTitles
import app.katari.entry.translation.ui.newchapters.NewChapterTranslationSetup
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.text.recognition.api.TextRecognitionFeature
import app.katari.text.recognition.api.host.TextRecognitionHostActions
import app.katari.translation.api.TranslationFeature
import app.katari.translation.api.host.TranslationHostActions
import app.katari.tts.api.TtsFeature
import app.katari.video.engine.spi.VideoEngine
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactory
import dev.zacsweers.metrox.viewmodel.ViewModelAssistedFactoryKey
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.reader.loader.ReaderPageSessionLoader
import kotlinx.coroutines.CoroutineScope
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.service.EntryCustomCoverWriter
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.source.local.image.LocalCoverManager

/**
 * The manga reader's page loading and view model. The view model is internal to this module, which a contributed
 * class can't be, so its factory joins the app's view model factories through this container.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object MangaReaderBindings {
    @Provides
    internal fun pageSessionLoader(
        downloadManager: DownloadManager,
        downloadProvider: DownloadProvider,
        sourceManager: SourceManager,
        missingSources: ViewedMissingSources,
        webViewFeature: EntryWebViewFeature,
        errorMessages: SourceErrorMessages,
        pageStore: MangaPageStore,
        pageAcquisition: MangaPageAcquisitionCoordinator,
        archives: ArchiveOpener,
        @AppCoroutineScope appScope: CoroutineScope,
    ): ReaderPageSessionLoader = ReaderPageSessionLoader(
        archives = archives,
        downloadManager = downloadManager,
        downloadProvider = downloadProvider,
        sourceManager = sourceManager,
        missingSources = missingSources,
        webViewFeature = webViewFeature,
        errorMessages = errorMessages,
        pageStore = pageStore,
        pageAcquisition = pageAcquisition,
        appScope = appScope,
    )

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(ReaderViewModel::class)
    internal fun readerViewModelFactory(
        appContext: PlatformContext,
        sourceManager: SourceManager,
        webViewFeature: EntryWebViewFeature,
        childUnlocking: EntryChildUnlocking,
        mangaReaderSettings: MangaReaderSettings,
        getEntry: GetEntry,
        getEntryWithChapters: GetEntryWithChapters,
        childListFeature: EntryChildListFeature,
        entryProgressRepository: EntryProgressRepository,
        entryChapterGroupRepository: EntryChapterGroupRepository,
        entryRepository: EntryRepository,
        bookmarkFeature: EntryBookmarkFeature,
        viewerSettingBinder: ViewerSettingBinder,
        libraryPreferences: LibraryPreferences,
        localCoverManager: LocalCoverManager,
        customCoverWriter: EntryCustomCoverWriter,
        mediaSession: MangaMediaSessionProcessor,
        @AppCoroutineScope appScope: CoroutineScope,
        downloadManager: DownloadManager,
        downloadMaintenance: EntryDownloadMaintenanceFeature,
        downloadCache: DownloadCache,
        pageSessionLoader: ReaderPageSessionLoader,
        chapterTranslationStore: MangaChapterTranslationStore,
        chapterEnhancementStore: MangaChapterEnhancementStore,
        translationHostActions: TranslationHostActions,
        textRecognitionHostActions: TextRecognitionHostActions,
        translationFeature: TranslationFeature,
        translationLanguagesFeature: EntryTranslationLanguagesFeature,
        translateFeature: EntryTranslateFeature,
        translationSetups: EntryTranslateSetupController.Factory,
        newChapterTranslationSetups: NewChapterTranslationSetup.Factory,
        newChaptersFeature: EntryNewChaptersFeature,
        ttsFeature: TtsFeature,
        textRecognitionFeature: TextRecognitionFeature,
        enhancementCatalog: EnhancementCatalog,
        imageEnhancementFeature: ImageEnhancementFeature,
        userUpscalers: UserUpscalers,
        storageFiles: StorageFileResolver,
        modelArtifactStore: ModelArtifactStore,
        networkConnectivity: NetworkConnectivity,
        powerSource: PowerSource,
        pageImageExport: ReaderImageExport,
        progressOffers: EntryProgressOffers,
        readingSessionReports: ReadingSessionReports,
        videoEngine: VideoEngine,
        musicFocus: ReaderMusicFocus,
        singleTitles: ViewedSingleTitles,
    ): ViewModelAssistedFactory = object : ViewModelAssistedFactory {
        override fun create(extras: CreationExtras): ViewModel = ReaderViewModel(
            savedState = extras.createSavedStateHandle(),
            appContext = appContext,
            sourceManager = sourceManager,
            webViewFeature = webViewFeature,
            childUnlocking = childUnlocking,
            mangaReaderSettings = mangaReaderSettings,
            getEntry = getEntry,
            getEntryWithChapters = getEntryWithChapters,
            childListFeature = childListFeature,
            entryProgressRepository = entryProgressRepository,
            entryChapterGroupRepository = entryChapterGroupRepository,
            entryRepository = entryRepository,
            bookmarkFeature = bookmarkFeature,
            viewerSettingBinder = viewerSettingBinder,
            libraryPreferences = libraryPreferences,
            localCoverManager = localCoverManager,
            customCoverWriter = customCoverWriter,
            mediaSession = mediaSession,
            appScope = appScope,
            downloadManager = downloadManager,
            downloadMaintenance = downloadMaintenance,
            downloadCache = downloadCache,
            pageSessionLoader = pageSessionLoader,
            chapterTranslationStore = chapterTranslationStore,
            chapterEnhancementStore = chapterEnhancementStore,
            translationHostActions = translationHostActions,
            textRecognitionHostActions = textRecognitionHostActions,
            translationFeature = translationFeature,
            translationLanguagesFeature = translationLanguagesFeature,
            translateFeature = translateFeature,
            translationSetups = translationSetups,
            newChapterTranslationSetups = newChapterTranslationSetups,
            newChaptersFeature = newChaptersFeature,
            ttsFeature = ttsFeature,
            textRecognitionFeature = textRecognitionFeature,
            enhancementCatalog = enhancementCatalog,
            imageEnhancementFeature = imageEnhancementFeature,
            userUpscalers = userUpscalers,
            storageFiles = storageFiles,
            modelArtifactStore = modelArtifactStore,
            networkConnectivity = networkConnectivity,
            powerSource = powerSource,
            pageImageExport = pageImageExport,
            progressOffers = progressOffers,
            sessionReport = readingSessionReports.start(EntryType.MANGA),
            videoEngine = videoEngine,
            musicFocus = musicFocus,
            singleTitles = singleTitles,
        )
    }
}
