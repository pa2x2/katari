package eu.kanade.tachiyomi.ui.reader

import androidx.annotation.IntRange
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.core.platform.power.PowerSource
import app.katari.enhancement.api.EnhancementCatalog
import app.katari.enhancement.api.ImageEnhancementFeature
import app.katari.enhancement.api.user.UserUpscalers
import app.katari.entry.interactions.child.EntryChildListFeature
import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.manga.download.DownloadManager
import app.katari.entry.interactions.manga.download.model.MangaDownload
import app.katari.entry.interactions.manga.enhancement.artifact.MangaChapterEnhancementStore
import app.katari.entry.interactions.manga.media.session.MangaMediaSessionProcessor
import app.katari.entry.interactions.manga.reader.image.enhancement.ReaderPageEnhancement
import app.katari.entry.interactions.manga.reader.music.ReaderChapterMusic
import app.katari.entry.interactions.manga.reader.music.ReaderMusicFocus
import app.katari.entry.interactions.manga.reader.settings.MangaReaderSettingsBindings
import app.katari.entry.interactions.manga.reader.stored.MangaReaderStoredResults
import app.katari.entry.interactions.manga.reader.text.session.MangaReaderTextSession
import app.katari.entry.interactions.manga.reader.text.session.MangaTextProcessAheadPolicy
import app.katari.entry.interactions.manga.reader.text.speech.MangaTranslationSpeechController
import app.katari.entry.interactions.manga.reader.text.translation.MangaPageTranslator
import app.katari.entry.interactions.manga.reader.text.translation.MangaReaderTranslateNewChapters
import app.katari.entry.interactions.manga.reader.text.translation.MangaReaderTranslationSetup
import app.katari.entry.interactions.manga.reader.text.translation.MangaTextTranslationController
import app.katari.entry.interactions.manga.reader.text.translation.MangaTranslationLanguageStore
import app.katari.entry.interactions.manga.state.mangaProgressState
import app.katari.entry.interactions.manga.state.resumePageIndex
import app.katari.entry.interactions.manga.translation.artifact.MangaChapterTranslationStore
import app.katari.entry.interactions.manga.translation.context.mangaWorkContext
import app.katari.entry.interactions.media.handoff.EntryProgressOffers
import app.katari.entry.interactions.media.session.EntryMediaSessionActivitySession
import app.katari.entry.interactions.media.session.EntryMediaSessionEvent
import app.katari.entry.interactions.media.session.ReadingClock
import app.katari.entry.interactions.newchapters.EntryNewChaptersFeature
import app.katari.entry.interactions.reader.image.export.ReaderImageExport
import app.katari.entry.interactions.reader.navigation.EntryReaderNavigationPresentation
import app.katari.entry.interactions.reader.navigation.EntryReaderNavigationPresenter
import app.katari.entry.interactions.reader.preparation.ReaderChapterPreparationPolicy
import app.katari.entry.interactions.reader.settings.MangaReaderSettings
import app.katari.entry.interactions.reader.settings.ReaderOrientation
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.interactions.reader.tools.MangaReaderTool
import app.katari.entry.interactions.runtime.usage.ReadingSessionReport
import app.katari.entry.interactions.source.EntryChildUnlocking
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.interactions.source.EntryWebViewFeature
import app.katari.entry.interactions.state.EntryBookmarkFeature
import app.katari.entry.interactions.translate.EntryTranslateFeature
import app.katari.entry.interactions.translation.EntryTranslationLanguagesFeature
import app.katari.entry.interactions.viewer.EntryChildDirection
import app.katari.entry.interactions.viewer.EntryChildTransition
import app.katari.entry.interactions.viewer.arrival.ChapterAhead
import app.katari.entry.interactions.viewer.arrival.ChapterArrivals
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadConsent
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadQuestion
import app.katari.entry.interactions.viewer.single.ViewedSingleTitles
import app.katari.entry.translation.ui.newchapters.NewChapterTranslationSetup
import app.katari.entry.translation.ui.setup.EntryTranslateGroup
import app.katari.entry.translation.ui.setup.EntryTranslateSetupController
import app.katari.entry.viewer.settings.ResolvedViewerSetting
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ViewerSettingSource
import app.katari.entry.viewer.settings.shared.ReaderSettingsSection
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import app.katari.entry.viewer.settings.updateEntry
import app.katari.language.api.tag.LanguageTag
import app.katari.model.artifacts.api.ModelArtifactStore
import app.katari.text.recognition.api.TextRecognitionFeature
import app.katari.text.recognition.api.host.TextRecognitionHostActions
import app.katari.translation.api.TranslationFeature
import app.katari.translation.api.host.TranslationHostActionResult
import app.katari.translation.api.host.TranslationHostActions
import app.katari.tts.api.TtsFeature
import app.katari.tts.ui.playback.ShortFormSpeechFailure
import app.katari.video.engine.spi.VideoEngine
import eu.kanade.domain.source.language.contentLanguage
import eu.kanade.tachiyomi.data.database.models.toDomainChapter
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.ui.reader.handoff.ReaderProgressOffer
import eu.kanade.tachiyomi.ui.reader.handoff.readerProgressOffer
import eu.kanade.tachiyomi.ui.reader.loader.ChapterLoader
import eu.kanade.tachiyomi.ui.reader.loader.ReaderLoadException
import eu.kanade.tachiyomi.ui.reader.loader.ReaderPageSessionLoader
import eu.kanade.tachiyomi.ui.reader.loader.scheduling.LoadAheadNetworkPolicy
import eu.kanade.tachiyomi.ui.reader.loader.scheduling.ReaderReadAhead
import eu.kanade.tachiyomi.ui.reader.model.InsertPage
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.ReaderChapterGroup
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.model.ref
import eu.kanade.tachiyomi.ui.reader.model.toEntryChapter
import eu.kanade.tachiyomi.ui.reader.model.toReaderChapter
import eu.kanade.tachiyomi.ui.reader.model.unref
import eu.kanade.tachiyomi.ui.reader.navigation.ChapterOpenException
import eu.kanade.tachiyomi.ui.reader.navigation.MangaReaderJumpHistory
import eu.kanade.tachiyomi.ui.reader.navigation.ReaderChapterFiles
import eu.kanade.tachiyomi.ui.reader.progress.ChapterReadingTracker
import eu.kanade.tachiyomi.ui.reader.progress.PageReading
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupState
import eu.kanade.tachiyomi.ui.reader.startup.ReaderStartupStep
import eu.kanade.tachiyomi.ui.reader.startup.toReaderStartupFailure
import eu.kanade.tachiyomi.ui.reader.viewer.current
import eu.kanade.tachiyomi.util.lang.byteSize
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.storage.StorageFileNames
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.resubscribeOnFailure
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.download.model.DownloadSharing
import tachiyomi.domain.entry.interactor.GetEntry
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.model.ChapterGroupId
import tachiyomi.domain.entry.model.ChapterGroupTitle
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.model.heading
import tachiyomi.domain.entry.model.joinedScanlators
import tachiyomi.domain.entry.model.progressResourceKey
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.service.EntryChapterFilters
import tachiyomi.domain.entry.service.EntryCustomCoverWriter
import tachiyomi.domain.entry.service.areInSeveralLanguages
import tachiyomi.domain.entry.service.readingPastLocks
import tachiyomi.domain.entry.service.sortedForReading
import tachiyomi.domain.entry.service.withoutDuplicateNumbers
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.i18n.*
import tachiyomi.i18n.platform.stringResource
import tachiyomi.i18n.text.joinToLine
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.image.LocalCoverManager
import java.io.File
import java.io.InputStream
import java.time.Instant
import kotlin.getValue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Presenter used by the activity to perform background operations.
 */
internal class ReaderViewModel(
    private val savedState: SavedStateHandle,
    private val appContext: PlatformContext,
    private val sourceManager: SourceManager,
    private val webViewFeature: EntryWebViewFeature,
    /** Takes an end page to the page at its source of a next chapter locked there. */
    internal val childUnlocking: EntryChildUnlocking,
    private val mangaReaderSettings: MangaReaderSettings,
    private val getEntry: GetEntry,
    private val getEntryWithChapters: GetEntryWithChapters,
    childListFeature: EntryChildListFeature,
    private val entryProgressRepository: EntryProgressRepository,
    private val entryChapterGroupRepository: EntryChapterGroupRepository,
    private val entryRepository: EntryRepository,
    private val bookmarkFeature: EntryBookmarkFeature,
    private val viewerSettingBinder: ViewerSettingBinder,
    private val libraryPreferences: LibraryPreferences,
    private val localCoverManager: LocalCoverManager,
    private val customCoverWriter: EntryCustomCoverWriter,
    private val mediaSession: MangaMediaSessionProcessor,
    private val appScope: CoroutineScope,
    private val downloadManager: DownloadManager,
    private val downloadMaintenance: EntryDownloadMaintenanceFeature,
    private val pageSessionLoader: ReaderPageSessionLoader,
    private val chapterTranslationStore: MangaChapterTranslationStore,
    chapterEnhancementStore: MangaChapterEnhancementStore,
    private val translationHostActions: TranslationHostActions,
    private val textRecognitionHostActions: TextRecognitionHostActions,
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
    private val pageImageExport: ReaderImageExport,
    private val progressOffers: EntryProgressOffers,
    internal val sessionReport: ReadingSessionReport,
    videoEngine: VideoEngine,
    musicFocus: ReaderMusicFocus,
    singleTitles: ViewedSingleTitles,
    private val chapterArrivals: ChapterArrivals,
) : ViewModel() {

    val singleTitle = singleTitles.start(viewModelScope)

    private val navigationPresenter = EntryReaderNavigationPresenter(getEntryWithChapters, childListFeature)

    val chapterFiles = ReaderChapterFiles(downloadManager, chapterArrivals)
    private val chapterAhead = ChapterAhead(viewModelScope, chapterArrivals)

    /** Asked before a chapter the person opens downloads on a network that costs them. */
    val downloadQuestion = ChapterDownloadQuestion()

    private val mutableState = MutableStateFlow(State())
    val state = mutableState.asStateFlow()

    private val mutableCurrentPage = MutableStateFlow(-1)

    /**
     * The number of the page being read, or -1 before one shows. It is apart from [state] because it changes while the
     * pages scroll, where recomposing everything that shows the rest of the state drops frames.
     */
    val currentPage = mutableCurrentPage.asStateFlow()

    private val mutableSettingsBindings = MutableStateFlow<MangaReaderSettingsBindings?>(null)
    val settingsBindings = mutableSettingsBindings.asStateFlow()

    /** Settings for the opened entry; only valid once [State.manga] is set. */
    val readerSettings: MangaReaderSettingsBindings
        get() = checkNotNull(mutableSettingsBindings.value) {
            "Reader settings are unavailable before the entry is loaded"
        }

    val jumpHistory = MangaReaderJumpHistory()

    val toolLayout: Preference<ViewerToolLayout<MangaReaderTool>> get() = mangaReaderSettings.toolLayout

    val sourcesInitialized: StateFlow<Boolean> = sourceManager.isInitialized

    /** The reading mode the pages show in, with the default resolved. */
    val effectiveReadingMode: StateFlow<ReadingMode> = state
        .map { ReadingMode.fromPreference(it.effectiveReadingMode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ReadingMode.fromPreference(state.value.effectiveReadingMode))

    val offersPageSaving: Boolean get() = pageImageExport.offersSaving

    private val keptEnhancements = MangaReaderStoredResults(
        downloadManager = downloadManager,
        sourceManager = sourceManager,
        series = { series.value },
        read = chapterEnhancementStore::read,
        changes = chapterEnhancementStore.changes,
        scope = viewModelScope,
    )

    val pageEnhancement = ReaderPageEnhancement(
        catalog = enhancementCatalog,
        feature = imageEnhancementFeature,
        userUpscalers = userUpscalers,
        files = storageFiles,
        store = modelArtifactStore,
        settings = settingsBindings,
        kept = keptEnhancements::of,
        scope = viewModelScope,
    )
    val offersPageSharing: Boolean get() = pageImageExport.offersSharing
    val offersPageCopying: Boolean get() = pageImageExport.offersCopying

    private val readAhead = ReaderReadAhead(LoadAheadNetworkPolicy(networkConnectivity))

    private val textProcessAhead = MangaTextProcessAheadPolicy(networkConnectivity, powerSource, viewModelScope)

    /**
     * The series the current chapter belongs to, once it is loaded. In a merged entry that is the chapter's member, not
     * the opened entry: page language and translation settings are kept per member, as downloads and background
     * translations of its chapters read them, and the member's source declares the language its pages are in.
     */
    private val series: StateFlow<Entry?> = state
        .map { it.currentChapter?.manga ?: it.manga }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Translates text recognized on pages. */
    val textTranslation = MangaTextTranslationController(
        feature = translationFeature,
        hostActions = translationHostActions,
        scope = viewModelScope,
        languageStore = MangaTranslationLanguageStore(feature = translationLanguagesFeature, series = series),
    )

    val textTranslationSpeech = MangaTranslationSpeechController(
        feature = ttsFeature,
        translation = textTranslation.hostCoordinator.controller.state,
        scope = viewModelScope,
        onFailure = { eventChannel.trySend(Event.TranslationSpeechFailed(it)) },
    )

    val chapterMusic = ReaderChapterMusic(
        engine = videoEngine,
        focus = musicFocus,
        settings = settingsBindings.filterNotNull(),
        speaking = textTranslationSpeech.state.map { it.phase != null },
        scope = viewModelScope,
    )

    /** Whether the series' new chapters are translated in the background, as the languages sheet sets it. */
    val translateNewChapters = MangaReaderTranslateNewChapters(
        scope = viewModelScope,
        series = series,
        newChapters = newChaptersFeature,
        translate = translateFeature,
        setup = newChapterTranslationSetups.create(viewModelScope),
    )

    private val storedTranslations = MangaReaderStoredResults(
        downloadManager = downloadManager,
        sourceManager = sourceManager,
        series = { series.value },
        read = chapterTranslationStore::read,
        changes = chapterTranslationStore.changes,
        scope = viewModelScope,
    )

    /** Recognizes page text while the reader's translate mode is on. */
    val textSession = MangaReaderTextSession(
        recognition = textRecognitionFeature,
        modelStore = modelArtifactStore,
        translator = MangaPageTranslator(
            feature = translationFeature,
            languages = textTranslation.hostCoordinator.languages,
            engineName = textTranslation::pageEngineName,
        ),
        scope = viewModelScope,
        declaredLanguage = combine(series, state.map { it.currentChapter?.language }) { entry, chapterLanguage ->
            entry?.let {
                contentLanguage(it, chapterLanguage, (sourceManager.get(it.source) as? EntryCatalogueSource)?.lang)
            }?.let(LanguageTag::parse)
        },
        pageLanguage = textTranslation.pageLanguage,
        network = networkConnectivity.state(),
        storedTranslation = { page -> storedTranslations.of(page.chapter) },
        work = { series.value?.let { mangaWorkContext(it.title, it.description) } },
    )

    /** What translating the pages still needs, asked for when it is turned on. */
    val translationSetup = MangaReaderTranslationSetup(
        scope = viewModelScope,
        session = textSession,
        controller = translationSetups.create(viewModelScope),
        chapter = {
            series.value?.let { entry ->
                EntryTranslateGroup(
                    entry = entry,
                    language = state.value.currentChapter?.language,
                    engine = textTranslation.hostCoordinator.languages.choices.value.engine,
                )
            }
        },
        onSettled = { group ->
            textTranslation.hostCoordinator.languages.selectEngine(group.engine)
            textTranslation.onResume()
        },
    )

    /** Languages page text can be read in. */
    val textRecognitionLanguages: List<LanguageTag>
        get() = textRecognitionHostActions.supportedLanguages

    /**
     * Reads the series' pages in [language] from now on, which also becomes a recent language in every translation
     * picker, or in the language the source declares again when [language] is null.
     */
    fun chooseTextLanguage(language: LanguageTag?) {
        language?.let(translationHostActions::recordRecentLanguage)
        textTranslation.choosePageLanguage(language)
    }

    init {
        settingsBindings
            .filterNotNull()
            .flatMapLatest { settings -> settings.pageTextTranslationOverlay.state.map { it.effectiveValue } }
            .distinctUntilChanged()
            .onEach(textSession::setOverlay)
            .launchIn(viewModelScope)
        // A download or disclosure accepted from the translation popup lets page translations continue.
        textTranslation.hostCoordinator.results
            .filter { it == TranslationHostActionResult.Completed || it == TranslationHostActionResult.ModelsReady }
            .onEach { textSession.resume() }
            .launchIn(viewModelScope)
        translateNewChapters.setupFixes
            .onEach { textSession.resume() }
            .launchIn(viewModelScope)
    }

    private val initialState = InitialState.from(savedState)

    val mangaId = initialState.mangaId
    val hasValidArgs = initialState.hasValidArgs

    private val eventChannel = Channel<Event>()
    val eventFlow = eventChannel.receiveAsFlow()
    private val activitySession = EntryMediaSessionActivitySession()
    private val activityMutex = Mutex()

    // Serializes the progress writes, which outlive the reader, so they are applied in the order the pages were shown
    private val progressWrites = Mutex()

    // Main thread only
    private var pendingProgress: PendingChapterProgress? = null
    private var pendingProgressSave: Job? = null

    private val readingTracker = ChapterReadingTracker()

    // The last page of a chapter reading has got to without finishing it: the controls went there, or its image isn't
    // shown yet. Turning on past it finishes the chapter
    private var unfinishedEnd: PendingChapterProgress? = null
    private var finishOnceShown: Job? = null

    /**
     * The manga loaded in the reader. It can be null when instantiated for a short time.
     */
    val manga: Entry?
        get() = state.value.manga

    /**
     * The chapter id of the currently loaded chapter. Used to restore from process kill.
     */
    private var chapterId = initialState.chapterId
        set(value) {
            savedState["chapter_id"] = value
            field = value
        }

    /**
     * The visible page index of the currently loaded chapter. Used to restore from process kill.
     */
    private var chapterPageIndex = initialState.pageIndex
        set(value) {
            savedState["page_index"] = value
            field = value
        }

    private var initialPageIndexPending = chapterPageIndex >= 0

    /**
     * The chapter loader for the loaded manga. It'll be null until [manga] is set.
     */
    private var loader: ChapterLoader? = null

    /** Times what the reader records as read, running while the reader is in front. */
    private val readingClock = ReadingClock(sessionReport::active)

    private var chapterToDownload: MangaDownload? = null
    private var nextChapterPreparationJob: Job? = null
    private var nextChapterPreparationId: Long? = null
    private var startupJob: Job? = null

    /**
     * Chapter list for the active manga. Empty until [loadInitialChapter] loads it, which happens before any chapter
     * is shown.
     */
    @Volatile
    private var chapterList: List<ReaderChapter> = emptyList()

    private suspend fun loadChapterList(manga: Entry): List<ReaderChapter> {
        val entry = getEntry.await(manga.id)
            ?: throw ReaderLoadException("Entry ${manga.id} not found", canRetry = false)
        val merged = getEntryWithChapters.awaitMerged(manga, leaveOutHidden = true, keptChapterId = chapterId)
        val chapters = merged.chapters
        val mergedEntryIds = chapters.map { it.entryId }.distinct()
        val progressByChapterId = mergedEntryIds
            .flatMap { entryId -> entryProgressRepository.getByEntryId(entryId) }
            .associateBy { it.chapterId }
        val mangaById = mergedEntryIds.associateWith { entryId -> getEntry.await(entryId) }

        val selectedChapter = chapters.find { it.id == chapterId }
            ?: throw ReaderLoadException(
                message = "Requested chapter of id $chapterId not found in chapter list",
                canRetry = false,
            )

        val reading = merged.viewing(manga, selectedChapter)
        val chaptersForReader = when {
            (readerSettings.skipRead.effectiveValue || readerSettings.skipFiltered.effectiveValue) -> {
                val filters = EntryChapterFilters(manga, libraryPreferences.downloadedOnly.get())
                val shownIds = if (readerSettings.skipFiltered.effectiveValue) {
                    filters.shownIds(chapters, reading) { chapter ->
                        chapterFiles.isHere(mangaById[chapter.entryId] ?: manga, chapter)
                    }
                } else {
                    null
                }
                val filteredChapters = chapters.filterNot {
                    (readerSettings.skipRead.effectiveValue && it.read) || (shownIds != null && it.id !in shownIds)
                }

                if (filteredChapters.any { it.id == chapterId }) {
                    filteredChapters
                } else {
                    filteredChapters + listOf(selectedChapter)
                }
            }
            else -> chapters
        }

        val groupTitles = mergedEntryIds
            .flatMap { entryId -> entryChapterGroupRepository.getByEntryId(entryId) }
            .associate { ChapterGroupId(it.entryId, it.key) to it.heading }
        val severalLanguages = chapters.areInSeveralLanguages()
        return chaptersForReader
            .sortedForReading(entry, reading, mergedEntryIds, complete = chapters)
            .run {
                if (readerSettings.skipDuplicate.effectiveValue) withoutDuplicateNumbers(selectedChapter) else this
            }
            .run {
                if (libraryPreferences.downloadedOnly.get()) {
                    filter { chapter -> mangaById[chapter.entryId]?.let { chapterFiles.isHere(it, chapter) } == true }
                } else {
                    this
                }
            }
            .readingPastLocks(Clock.System.now().toEpochMilliseconds()) { it.id == chapterId }
            .map { (chapter, lockedAfter) ->
                ReaderChapter(
                    chapter = chapter.toReaderChapter(),
                    manga = mangaById[chapter.entryId],
                    group = chapter.groupKey?.let {
                        ReaderChapterGroup(
                            it,
                            groupTitles[ChapterGroupId(chapter.entryId, it)] ?: ChapterGroupTitle.of(it, title = it),
                        )
                    },
                    openingTime = sessionReport.openingTime,
                    lockedAfter = lockedAfter,
                    showsLanguage = severalLanguages,
                ).apply {
                    savedPage = progressByChapterId[chapter.id].savedPage
                    requestedPage = savedPage
                }
            }
    }

    init {
        // To save state
        state.map { it.viewerChapters?.current }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach { currentChapter ->
                chapterId = currentChapter.chapter.id!!
            }
            .launchIn(viewModelScope)

        // A chapter with a stored translation opens with its translations drawn over the pages.
        state.map { it.currentChapter }
            .filterNotNull()
            .distinctUntilChanged()
            .onEach { chapter ->
                if (storedTranslations.of(chapter) != null) eventChannel.send(Event.StoredTranslationOpened)
            }
            .launchIn(viewModelScope)

        state.map { it.dialog is Dialog.ChapterNavigation }
            .distinctUntilChanged()
            .flatMapLatest { visible -> if (visible) observeChapterNavigation() else emptyFlow() }
            .onEach { presentation ->
                mutableState.update { state ->
                    if (state.dialog is Dialog.ChapterNavigation) {
                        state.copy(dialog = Dialog.ChapterNavigation(presentation))
                    } else {
                        state
                    }
                }
            }
            .launchIn(viewModelScope)

        if (hasValidArgs) {
            startInitialChapterLoad()
        }
    }

    // Cleared once the reader is left for good, when its activity finishes or its desktop screen leaves the navigation
    override fun onCleared() {
        sessionReport.endReading(effectiveReadingMode.value)
        saveChapterProgress()
        deletePendingChapters()
        textTranslationSpeech.close()
        chapterMusic.close()
        textTranslation.close()
        val currentChapters = state.value.viewerChapters
        if (currentChapters != null) {
            currentChapters.unref()
            chapterToDownload?.let {
                downloadManager.addDownloadsToStartOfQueue(listOf(it))
            }
        }
    }

    /**
     * Retries loading the originally requested chapter without changing its saved identity or page.
     */
    fun retryInitialChapter() {
        val failure = state.value.startupState as? ReaderStartupState.Failed ?: return
        if (!failure.canRetry) return
        startInitialChapterLoad()
    }

    private fun startInitialChapterLoad() {
        startupJob?.cancel()
        mutableState.update { it.copy(startupState = ReaderStartupState.Loading()) }
        startupJob = viewModelScope.launch { loadInitialChapter() }
    }

    /** Initializes reader-owned dependencies once, then loads the saved requested chapter. */
    private suspend fun loadInitialChapter() {
        withIOContext {
            try {
                val activeLoader = loader ?: run {
                    val entry = getEntry.await(mangaId)
                        ?: throw ReaderLoadException(
                            message = "Requested entry of id $mangaId not found",
                            canRetry = false,
                        )
                    sessionReport.sourceKnown(entry.source)
                    val _ = singleTitle.open(entry)
                    if (!sourceManager.isInitialized.value) showStartupStep(ReaderStartupStep.LoadingExtensions)
                    sourceManager.isInitialized.first { it }
                    installViewerSettingBindings(entry)
                    pageSessionLoader.chapterLoader(appContext, entry, chapterArrivals).also { loader = it }
                }
                if (chapterList.isEmpty()) {
                    chapterList = loadChapterList(checkNotNull(manga))
                    watchProgressOffers()
                }
                val requestedChapter = chapterList.firstOrNull { chapterId == it.chapter.id }
                    ?: throw ReaderLoadException(
                        message = "Requested chapter of id $chapterId not found in chapter list",
                        canRetry = false,
                    )
                val _ = loadChapter(
                    activeLoader,
                    requestedChapter,
                    downloadQuestion,
                    atSavedPlace = true,
                    onStep = ::showStartupStep,
                )
                mutableState.update { it.copy(startupState = ReaderStartupState.Ready) }
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    throw e
                }
                logcat(LogPriority.ERROR, e) { "Failed to open the initial reader chapter" }
                mutableState.update { it.copy(startupState = e.toReaderStartupFailure()) }
            }
        }
    }

    private fun showStartupStep(step: ReaderStartupStep) {
        mutableState.update { state ->
            if (state.startupState is ReaderStartupState.Loading) {
                state.copy(startupState = ReaderStartupState.Loading(step))
            } else {
                state
            }
        }
    }

    /**
     * Loads the given [chapter] with this [loader] and updates the currently active chapters. [atSavedPlace] opens it
     * where it is saved once it has loaded, as progress from another device can arrive while it loads.
     * Callers must handle errors.
     */
    private suspend fun loadChapter(
        loader: ChapterLoader,
        chapter: ReaderChapter,
        consent: ChapterDownloadConsent,
        pageIndex: Int? = null,
        atSavedPlace: Boolean = false,
        onStep: (ReaderStartupStep) -> Unit = {},
    ): ViewerChapters {
        loader.loadChapter(chapter, consent, onStep)
        if (atSavedPlace) {
            chapter.savedPage = savedPage(chapter)
            chapter.requestedPage = chapter.savedPage
        }

        if (initialPageIndexPending && chapterPageIndex >= 0) {
            chapter.requestedPage = chapterPageIndex
            initialPageIndexPending = false
        }

        pageIndex?.let { chapter.requestedPage = it.coerceIn(0, chapter.pages!!.lastIndex) }

        val newChapters = viewerChaptersAround(chapter)

        withUIContext {
            mutableState.update {
                // Add new references first to avoid unnecessary recycling
                newChapters.ref()
                it.viewerChapters?.unref()

                chapterToDownload = cancelQueuedDownloads(newChapters.current)
                it.copy(
                    viewerChapters = newChapters,
                    bookmarked = newChapters.current.chapter.bookmark,
                )
            }
        }
        return newChapters
    }

    private fun viewerChaptersAround(chapter: ReaderChapter): ViewerChapters {
        val chapterPos = chapterList.indexOf(chapter)
        return ViewerChapters(
            chapter,
            chapterList.getOrNull(chapterPos - 1),
            chapterList.getOrNull(chapterPos + 1),
        )
    }

    /**
     * Lists the chapters again, as when the reader's settings changed which ones reading skips. The chapter being read
     * stays, between its new neighbours; those listed before keep what they have loaded.
     */
    private suspend fun relistChapters() {
        val manga = manga ?: return
        val listed = chapterList.associateBy { it.chapter.id }
        if (listed.isEmpty()) return
        val relisted = try {
            withIOContext { loadChapterList(manga) }
        } catch (e: ReaderLoadException) {
            // Such as when the series dropped the chapter meanwhile: reading goes on in the list as it was
            logcat(LogPriority.ERROR, e) { "Failed to list the chapters again" }
            return
        }
        chapterList = relisted.map { chapter ->
            listed[chapter.chapter.id]?.also { it.lockedAfter = chapter.lockedAfter } ?: chapter
        }
        jumpHistory.returnTarget?.let { target ->
            if (chapterList.none { it.chapter.id == target.chapterId }) jumpHistory.dismiss()
        }
        val current = getCurrentChapter() ?: return
        val newChapters = viewerChaptersAround(current)
        mutableState.update {
            newChapters.ref()
            it.viewerChapters?.unref()
            it.copy(viewerChapters = newChapters)
        }
    }

    /**
     * Called when the user changed to the given [chapter] when changing pages from the viewer.
     * It's used only to set this chapter as active.
     */
    private fun loadNewChapter(chapter: ReaderChapter) {
        val loader = loader ?: return

        viewModelScope.launchIO {
            logcat { "Loading ${chapter.chapter.url}" }

            recordTimeRead(readingClock.lap())

            try {
                // Its pages were read to get here, so nothing is left to download
                val _ = loadChapter(loader, chapter, ChapterDownloadConsent.NOT_ASKED)
            } catch (e: Throwable) {
                if (e is CancellationException) {
                    throw e
                }
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    /**
     * Called when the user explicitly moves to another chapter through the reader controls, to its page [pageIndex].
     * Returns the index of the page to show, or null when the reader has nothing to load it with.
     *
     * @throws ChapterOpenException when the chapter didn't load; [retry] is the move it offers to make again.
     */
    private suspend fun openChapter(chapter: ReaderChapter, pageIndex: Int, retry: suspend () -> Int?): Int? {
        val loader = loader ?: return null

        logcat { "Loading adjacent ${chapter.chapter.url}" }

        mutableState.update { it.copy(isLoadingAdjacentChapter = true) }
        try {
            withIOContext {
                loadChapter(loader, chapter, downloadQuestion, pageIndex)
            }
            return chapter.requestedPage
        } catch (e: Throwable) {
            if (e is CancellationException) {
                throw e
            }
            // They said no a moment ago
            if ((e as? ReaderLoadException)?.neededDownload != null) return null
            logcat(LogPriority.ERROR, e)
            val failed = appContext.stringResource(MR.strings.open_failed_named, chapter.chapter.name)
            val canRetry = (e as? ReaderLoadException)?.canRetry ?: true
            throw ChapterOpenException(joinToLine(failed, e.message), e, retry.takeIf { canRetry })
        } finally {
            mutableState.update { it.copy(isLoadingAdjacentChapter = false) }
        }
    }

    /**
     * Loads a destination after its chapter transition becomes active or its failure is retried. One that has to be
     * downloaded where that costs the person fails, and its transition offers the download, which gives [consent].
     */
    suspend fun loadChapterForTransition(
        chapter: ReaderChapter,
        preloadImages: Boolean = false,
        consent: ChapterDownloadConsent = ChapterDownloadConsent.NOT_ASKED,
    ) {
        if (chapter.state is ReaderChapter.State.Loaded) {
            if (preloadImages) preloadFirstChapterImages(chapter)
            return
        }
        if (chapter.state == ReaderChapter.State.Loading) {
            if (preloadImages) {
                chapter.stateFlow.first { it != ReaderChapter.State.Loading }
                if (chapter.state is ReaderChapter.State.Loaded) preloadFirstChapterImages(chapter)
            }
            return
        }

        if (chapter.pageLoader?.isLocal == false) {
            val chapterManga = chapter.manga ?: manga ?: return
            val file = chapter.chapter.toDomainChapter()?.toEntryChapter() ?: return
            val isDownloaded = chapterFiles.isHere(chapterManga, file, skipCache = true)
            if (isDownloaded) {
                chapter.state = ReaderChapter.State.Wait
            }
        }

        if (chapter.state != ReaderChapter.State.Wait && chapter.state !is ReaderChapter.State.Error) {
            return
        }

        val loader = loader ?: return
        try {
            logcat { "Loading transition destination ${chapter.chapter.url}" }
            loader.loadChapter(chapter, consent)
            if (preloadImages) preloadFirstChapterImages(chapter)
        } catch (e: Throwable) {
            if (e is CancellationException) {
                throw e
            }
            return
        }
        eventChannel.trySend(Event.ReloadViewerChapters)
    }

    private fun preloadFirstChapterImages(chapter: ReaderChapter) {
        if (chapter.firstPagesPreloaded) return
        val firstPage = chapter.pages?.firstOrNull() ?: return
        val pageLoader = chapter.pageLoader ?: return
        pageLoader.preloadPage(firstPage)
        chapter.firstPagesPreloaded = true
    }

    /** The host replaced the viewer showing the pages, which starts on a single page. */
    fun onViewerChanged() {
        mutableState.update { it.copy(showsTwoPages = false) }
    }

    fun onShowsTwoPagesChanged(showsTwoPages: Boolean) {
        mutableState.update { it.copy(showsTwoPages = showsTwoPages) }
    }

    /** A page's image is on screen; a downloaded or local chapter's pages are on the device. */
    fun onPageShown(page: ReaderPage) {
        sessionReport.shown(
            downloaded = page.chapter.pageLoader?.isLocal == true,
            sourceWait = page.chapter.pageListWait.total + page.sourceWait.total,
        )
    }

    /**
     * Called every time a page changes on the reader. Used to mark the flag of chapters being
     * read, update tracking services, enqueue downloaded chapter deletion, and updating the active chapter if this
     * [page]'s chapter is different from the currently active. [jumped] when the controls moved to the page.
     */
    fun onPageSelected(page: ReaderPage, facing: ReaderPage? = null, jumped: Boolean = false) {
        pageEnhancement.onShown(page, facing)
        // InsertPage doesn't change page progress
        if (page is InsertPage) {
            return
        }

        // A turned page leaves the offer behind (D053)
        dismissProgressOffer()
        val selectedChapter = page.chapter
        val pages = selectedChapter.pages ?: return
        // With two pages showing, reading has reached the later one
        val lastShown = facing ?: page
        selectedChapter.chapter.id?.let { jumpHistory.observe(it, page.index) }
        readAhead.moveTo(lastShown, onlyOverWifi = readerSettings.loadAheadOnlyOverWifi.effectiveValue)

        showChapterPage(selectedChapter, page)
        recordChapterProgress(selectedChapter, page, lastShown, jumped)

        if (selectedChapter == getCurrentChapter()) {
            bringNextChapter()
            prepareNextChapterIfNeeded((lastShown.index + 1).toDouble() / pages.size)
        } else {
            logcat { "Setting ${selectedChapter.chapter.url} as active" }
            loadNewChapter(selectedChapter)
        }
    }

    private fun currentChapterProgression(): Double {
        val page = currentPage.value
        val totalPages = state.value.totalPages
        return if (page > 0 && totalPages > 0) {
            page.toDouble() / totalPages
        } else {
            0.0
        }
    }

    private fun bringNextChapter() {
        val next = state.value.viewerChapters?.next ?: return
        val chapter = next.chapter.toDomainChapter()?.toEntryChapter() ?: return
        chapterAhead.bring(chapter) { next.manga ?: manga }
    }

    private fun prepareNextChapterIfNeeded(progression: Double) {
        if (
            !ReaderChapterPreparationPolicy.shouldPrepare(
                enabled = readerSettings.prepareNextChapter.effectiveValue,
                progression = progression,
            )
        ) {
            return
        }
        val nextChapter = state.value.viewerChapters?.next ?: return
        val nextChapterId = nextChapter.chapter.id ?: return
        if (nextChapter.firstPagesPreloaded) return
        if (nextChapterPreparationId == nextChapterId && nextChapterPreparationJob?.isActive == true) return

        nextChapterPreparationId = nextChapterId
        nextChapterPreparationJob = viewModelScope.launchIO {
            try {
                loadChapterForTransition(nextChapter, preloadImages = true)
            } finally {
                if (nextChapterPreparationId == nextChapterId) {
                    nextChapterPreparationId = null
                    nextChapterPreparationJob = null
                }
            }
        }
    }

    /**
     * Removes [currentChapter] from download queue
     * if setting is enabled and [currentChapter] is queued for download
     */
    private fun cancelQueuedDownloads(currentChapter: ReaderChapter): MangaDownload? {
        return downloadManager.getQueuedDownloadOrNull(currentChapter.chapter.id!!)?.also {
            downloadManager.cancelQueuedDownloads(listOf(it))
        }
    }

    private fun showChapterPage(readerChapter: ReaderChapter, page: Page) {
        val pageIndex = page.index

        mutableCurrentPage.value = pageIndex + 1
        readerChapter.requestedPage = pageIndex
        chapterPageIndex = pageIndex
    }

    /**
     * Saves the last page read, and marks the chapter read once reading has got to its last page and that page shows.
     *
     * Completing a chapter is saved right away. Other page changes are saved once the reader settles on a page, or
     * when [saveChapterProgress] is called, so flipping through pages doesn't report progress on every page.
     */
    private fun recordChapterProgress(
        readerChapter: ReaderChapter,
        firstShown: ReaderPage,
        page: ReaderPage,
        jumped: Boolean,
    ) {
        leaveUnfinishedEnd(readerChapter)
        val current = getCurrentChapter()
        val reading = readingTracker.onPagesShown(
            chapterId = readerChapter.chapter.id,
            first = firstShown.index,
            last = page.index,
            endPage = readerChapter.pages?.lastIndex ?: return,
            savedPage = readerChapter.savedPage,
            turnedBackInto = chapterList.indexOf(readerChapter) < chapterList.indexOf(current),
            jumped = jumped,
        )
        // A page change in another chapter would replace that chapter's pending save
        if (pendingProgress?.chapter != readerChapter) saveChapterProgress()
        if (reading == PageReading.LOOKED_BACK || page.status is Page.State.Error) return

        val progress = PendingChapterProgress(readerChapter, page, observedAt = System.currentTimeMillis())
        if (reading == PageReading.END && page.status == Page.State.Ready) {
            finishChapter(progress)
            return
        }
        if (reading != PageReading.PLACE) {
            unfinishedEnd = progress
            if (reading == PageReading.END) {
                finishOnceShown = viewModelScope.launch {
                    page.statusFlow.first { it == Page.State.Ready }
                    finishChapter(progress)
                }
            }
        }
        if (!readingTracker.readingMoved) return
        pendingProgressSave?.cancel()
        readerChapter.savedPage = if (readerChapter.chapter.read) 0 else page.index
        pendingProgress = progress
        pendingProgressSave = viewModelScope.launch {
            delay(PROGRESS_SAVE_DELAY)
            saveChapterProgress()
        }
    }

    /** The reader got to [transition]; past the chapter's end, the chapter is finished however its last page was reached. */
    fun onTransitionReached(transition: EntryChildTransition<ReaderChapter>) {
        if (transition.direction == EntryChildDirection.NEXT && transition.from == unfinishedEnd?.chapter) {
            finishPassedChapter()
        }
    }

    // Turning on from a last page into the next chapter finishes its chapter; turning back or away doesn't
    private fun leaveUnfinishedEnd(chapterShown: ReaderChapter) {
        val unfinished = unfinishedEnd ?: return
        if (chapterList.indexOf(chapterShown) > chapterList.indexOf(unfinished.chapter)) {
            finishPassedChapter()
        } else {
            clearUnfinishedEnd()
        }
    }

    private fun finishPassedChapter() {
        val unfinished = unfinishedEnd ?: return
        if (unfinished.page.status is Page.State.Error) clearUnfinishedEnd() else finishChapter(unfinished)
    }

    private fun clearUnfinishedEnd() {
        unfinishedEnd = null
        finishOnceShown?.cancel()
        finishOnceShown = null
    }

    private fun finishChapter(progress: PendingChapterProgress) {
        clearUnfinishedEnd()
        progress.chapter.chapter.id?.let(sessionReport::finished)
        progress.chapter.savedPage = 0
        if (pendingProgress?.chapter == progress.chapter) {
            pendingProgressSave?.cancel()
            pendingProgress = null
        }
        writeChapterProgress(progress, completed = true)
    }

    /**
     * Writes the page change that hasn't been saved yet. Must be called on the main thread.
     */
    fun saveChapterProgress() {
        val progress = pendingProgress ?: return
        pendingProgress = null
        writeChapterProgress(progress, completed = false)
    }

    private fun writeChapterProgress(progress: PendingChapterProgress, completed: Boolean) {
        // On the app scope so it's saved even when the reader is closing. Immediate, and the mutex is fair, so the
        // writes land in the order they were made even when one of them suspends longer.
        appScope.launch(Dispatchers.Main.immediate) {
            progressWrites.withLock {
                withIOContext { updateChapterProgress(progress, completed) }
            }
        }
    }

    /**
     * Reports the observed chapter progress. Shared Feature participants decide which consequences are allowed.
     */
    private suspend fun updateChapterProgress(progress: PendingChapterProgress, completed: Boolean) {
        val readerChapter = progress.chapter
        val page = progress.page
        val timestamp = progress.observedAt
        val entryChapter = readerChapter.chapter.toDomainChapter()?.toEntryChapter() ?: return
        val visibleEntry = manga?.let { getEntry.await(it.id) } ?: return
        if (completed) {
            readerChapter.markRead()
            chapterToDownload = null
        }
        val pageCount = readerChapter.pages?.size ?: return
        val _ = mediaSession.onEvent(
            EntryMediaSessionEvent.Progressed(
                visibleEntry = visibleEntry,
                child = entryChapter,
                progress = mangaProgressState(
                    entryId = entryChapter.entryId,
                    chapterId = entryChapter.id,
                    resourceKey = entryChapter.progressResourceKey,
                    pageIndex = page.index.toLong(),
                    pageCount = pageCount.toLong(),
                    completed = readerChapter.chapter.read,
                    locatorUpdatedAt = timestamp,
                    completionUpdatedAt = if (completed) timestamp else 0L,
                ),
                fraction = page.number.toDouble() / pageCount,
                completeEquivalentChildrenByNumber = completed,
                deduplicateDownloadByNumber = readerSettings.skipDuplicate.effectiveValue,
            ),
        )
    }

    /** The reader came to the front: time read counts from now. */
    fun startReadTimer() = readingClock.start()

    /** The reader left the front: time read stops counting, and the time since the last record is handed back. */
    fun stopReadTimer(): Duration = readingClock.stop()

    /** Records the time read since the last record while the reader stays in front. */
    suspend fun checkpointHistory() {
        recordTimeRead(readingClock.lap())
    }

    /** Reports [timeRead] on the current chapter through the shared media-session boundary. */
    suspend fun recordTimeRead(timeRead: Duration) {
        val sessionReadDuration = timeRead.inWholeMilliseconds
        if (sessionReadDuration <= 0L) return
        activityMutex.withLock {
            val endTime = System.currentTimeMillis()
            val readerChapter = getCurrentChapter() ?: return@withLock
            val visibleEntry = manga?.let { getEntry.await(it.id) } ?: return@withLock
            val child = readerChapter.chapter.toDomainChapter()?.toEntryChapter() ?: return@withLock
            withContext(NonCancellable) {
                mediaSession.onEvent(
                    EntryMediaSessionEvent.ActivityRecorded(
                        visibleEntry = visibleEntry,
                        child = child,
                        activity = activitySession.record(
                            recordedAtEpochMillis = endTime,
                            durationMillis = sessionReadDuration,
                        ),
                    ),
                )
            }
        }
    }

    /**
     * Called from the activity to load and set the next chapter as active. Returns the index of the page to show, or
     * null when there is nowhere to go, and throws a [ChapterOpenException] when it didn't load; so do the other ways
     * to another chapter below.
     */
    suspend fun loadNextChapter(): Int? = state.value.viewerChapters?.next?.let { jumpTo(it, pageIndex = 0) }

    /**
     * Called from the activity to load and set the previous chapter as active.
     */
    suspend fun loadPreviousChapter(): Int? = state.value.viewerChapters?.previous?.let { jumpTo(it, pageIndex = 0) }

    /** Opens a chapter chosen from the table of contents at its saved reading position. */
    suspend fun loadNavigationChapter(chapterId: Long): Int? {
        val chapter = chapterList.firstOrNull { it.chapter.id == chapterId } ?: return null
        if (chapter == getCurrentChapter()) return null
        // Read afresh, as the table of contents names the stored place, which another device may have moved
        saveChapterProgress()
        chapter.savedPage = savedPage(chapter)
        return jumpTo(chapter, chapter.savedPage)
    }

    private suspend fun savedPage(chapter: ReaderChapter): Int = progressWrites.withLock {
        withIOContext { entryProgressRepository.getByChapterIds(listOfNotNull(chapter.chapter.id)) }
    }.firstOrNull().savedPage

    private suspend fun jumpTo(chapter: ReaderChapter, pageIndex: Int): Int? =
        jumpHistory.rememberSuccessfulJump {
            openChapter(chapter, pageIndex, retry = { jumpTo(chapter, pageIndex) })
        }

    /** Live status of the reader's navigable chapters, observed only while the table of contents is shown. */
    private fun observeChapterNavigation(): Flow<EntryReaderNavigationPresentation> = flow {
        val manga = manga ?: return@flow
        val readingOrder = chapterList.mapNotNull { it.chapter.toDomainChapter()?.toEntryChapter() }
        emitAll(navigationPresenter.observe(manga, readingOrder))
    }
        .resubscribeOnFailure(this@ReaderViewModel)
        .flowOn(Dispatchers.IO)

    suspend fun returnToPreviousPosition(): Int? {
        val target = jumpHistory.returnTarget ?: return null
        val chapter = chapterList.firstOrNull { it.chapter.id == target.chapterId } ?: return null
        if (
            chapter != getCurrentChapter() &&
            openChapter(chapter, target.pageIndex, retry = ::returnToPreviousPosition) == null
        ) {
            return null
        }
        val pageIndex = target.pageIndex.coerceIn(0, chapter.pages?.lastIndex ?: return null)
        jumpHistory.dismiss()
        return pageIndex
    }

    /** Offers where another device got to while reading, for as long as the reader is open (D053). */
    private fun watchProgressOffers() {
        val entryIds = chapterList.mapNotNullTo(mutableSetOf()) { it.chapter.manga_id }
        viewModelScope.launch {
            progressOffers.offers(entryIds).collect { offer ->
                // One that arrives before the first page shows is compared with that page
                val page = currentPage.first { it > 0 }
                val shown = readerProgressOffer(offer, chapterList, getCurrentChapter(), page - 1)
                    ?: return@collect
                mutableState.update { it.copy(progressOffer = shown) }
            }
        }
    }

    fun dismissProgressOffer() {
        if (state.value.progressOffer != null) mutableState.update { it.copy(progressOffer = null) }
    }

    /** Goes where the offer is, which the jump history can return from; the page index to show, or null. */
    suspend fun goToProgressOffer(): Int? {
        val offer = state.value.progressOffer ?: return null
        dismissProgressOffer()
        val chapter = chapterList.firstOrNull { it.chapter.id == offer.chapterId } ?: return null
        if (chapter != getCurrentChapter()) return jumpTo(chapter, offer.pageIndex)
        return offer.pageIndex.coerceIn(0, chapter.pages?.lastIndex ?: return null)
    }

    /**
     * Returns the currently active chapter.
     */
    private fun getCurrentChapter(): ReaderChapter? {
        return state.value.currentChapter
    }

    fun resolveChapterWebView(): EntryChildWebViewResolution? {
        val current = getCurrentChapter() ?: return null
        val owner = current.manga ?: manga ?: return null
        val child = current.chapter.toDomainChapter()?.toEntryChapter() ?: return null
        return webViewFeature.resolveChild(owner, child)
    }

    /**
     * Bookmarks the currently active chapter.
     */
    fun toggleChapterBookmark() {
        val current = getCurrentChapter() ?: return
        val owner = current.manga ?: manga ?: return
        val entryChapter = current.chapter.toDomainChapter()?.toEntryChapter() ?: return
        val bookmarked = !entryChapter.bookmark
        current.chapter.bookmark = bookmarked

        viewModelScope.launchNonCancellable {
            val _ = bookmarkFeature.setBookmarked(owner, listOf(entryChapter), bookmarked)
        }

        mutableState.update {
            it.copy(
                bookmarked = bookmarked,
            )
        }
    }

    /**
     * Returns the viewer position used by this manga or the default one.
     */
    fun getMangaReadingMode(resolveDefault: Boolean = true): Int {
        val state = state.value
        return if (resolveDefault) state.effectiveReadingMode else state.seriesReadingMode
    }

    private var readingModeJob: Job? = null

    /**
     * Updates the viewer position for the open manga.
     */
    fun setMangaReadingMode(readingMode: ReadingMode) {
        val manga = manga ?: return
        // Only the latest pick matters, and letting an older one finish last would restore its choice
        val previousJob = readingModeJob
        readingModeJob = viewModelScope.launchIO {
            previousJob?.cancelAndJoin()
            val binding = readerSettings.readingMode
            if (readingMode == ReadingMode.DEFAULT) {
                binding.clearEntryOverride()
            } else {
                binding.updateEntry(readingMode.flagValue)
            }
            val resolved = viewerSettingBinder.resolve(mangaReaderSettings.reading.readingMode, manga.id)
            updateReadingMode(resolved)
            val currChapters = state.value.viewerChapters
            if (currChapters != null) {
                // Save current page
                val currChapter = currChapters.current
                currChapter.requestedPage = chapterPageIndex.coerceAtLeast(0)
            }
        }
    }

    /**
     * Returns the orientation type used by this manga or the default one.
     */
    fun getMangaOrientation(resolveDefault: Boolean = true): Int {
        val state = state.value
        return if (resolveDefault) state.effectiveOrientation else state.seriesOrientation
    }

    private var orientationJob: Job? = null

    /**
     * Updates the orientation type for the open manga.
     */
    fun setMangaOrientationType(orientation: ReaderOrientation) {
        val manga = manga ?: return
        // Only the latest pick matters, and letting an older one finish last would restore its choice
        val previousJob = orientationJob
        orientationJob = viewModelScope.launchIO {
            previousJob?.cancelAndJoin()
            val binding = readerSettings.orientation
            if (orientation == ReaderOrientation.DEFAULT) {
                binding.clearEntryOverride()
            } else {
                binding.updateEntry(orientation.flagValue)
            }
            val resolved = viewerSettingBinder.resolve(mangaReaderSettings.reading.orientation, manga.id)
            updateOrientation(resolved)
            val currChapters = state.value.viewerChapters
            if (currChapters != null) {
                // Save current page
                val currChapter = currChapters.current
                currChapter.requestedPage = chapterPageIndex.coerceAtLeast(0)

                mutableState.update {
                    it.copy(
                        viewerChapters = currChapters,
                    )
                }
                eventChannel.send(Event.ReloadViewerChapters)
            }
        }
    }

    private suspend fun installViewerSettingBindings(entry: Entry) {
        val bindings = MangaReaderSettingsBindings.create(
            definitions = mangaReaderSettings,
            binder = viewerSettingBinder,
            entryId = entry.id,
        )
        val readingMode = bindings.readingMode.state.value
        val orientation = bindings.orientation.state.value
        mutableSettingsBindings.value = bindings
        mutableState.update {
            it.copy(
                manga = entry,
                effectiveReadingMode = readingMode.effectiveValue,
                seriesReadingMode = readingMode.seriesValueOrDefault(ReadingMode.DEFAULT.flagValue),
                effectiveOrientation = orientation.effectiveValue,
                seriesOrientation = orientation.seriesValueOrDefault(ReaderOrientation.DEFAULT.flagValue),
            )
        }

        bindings.readingMode.state
            .drop(1)
            .distinctUntilChanged()
            .onEach(::updateReadingMode)
            .launchIn(viewModelScope)
        bindings.orientation.state
            .drop(1)
            .distinctUntilChanged()
            .onEach(::updateOrientation)
            .launchIn(viewModelScope)
        combine(bindings.skipRead.state, bindings.skipFiltered.state, bindings.skipDuplicate.state) { skips ->
            skips.map { it.effectiveValue }
        }
            .distinctUntilChanged()
            .drop(1)
            .onEach { relistChapters() }
            .launchIn(viewModelScope)
        bindings.prepareNextChapter.state
            .onEach { setting ->
                if (setting.effectiveValue) {
                    prepareNextChapterIfNeeded(currentChapterProgression())
                }
            }
            .launchIn(viewModelScope)
    }

    private fun updateReadingMode(setting: ResolvedViewerSetting<Int>) {
        mutableState.update {
            it.copy(
                effectiveReadingMode = setting.effectiveValue,
                seriesReadingMode = setting.seriesValueOrDefault(ReadingMode.DEFAULT.flagValue),
            )
        }
    }

    private fun updateOrientation(setting: ResolvedViewerSetting<Int>) {
        mutableState.update {
            it.copy(
                effectiveOrientation = setting.effectiveValue,
                seriesOrientation = setting.seriesValueOrDefault(ReaderOrientation.DEFAULT.flagValue),
            )
        }
    }

    /** The series' own value or its source's suggestion, which the reader's buttons show, else [default]. */
    private fun ResolvedViewerSetting<Int>.seriesValueOrDefault(default: Int): Int = when (source) {
        ViewerSettingSource.ENTRY -> entryOverride ?: default
        ViewerSettingSource.SUGGESTION -> effectiveValue
        ViewerSettingSource.PROCESSOR_DEFAULT, ViewerSettingSource.PROFILE -> default
    }

    /** Switches between drawing translations over pages and translating tapped text, for this manga. */
    fun toggleTextTranslationOverlay() {
        // The session's state, not the setting: a chapter with a stored translation turns translations on by itself.
        val enabled = !textSession.state.value.overlay
        textSession.setOverlay(enabled)
        viewModelScope.launchIO { readerSettings.pageTextTranslationOverlay.updateEntry(enabled) }
    }

    /** Asks before the stored translation of the chapter on screen is deleted. */
    fun askDeleteStoredTranslation() {
        val chapter = getCurrentChapter() ?: return
        val entry = chapter.manga ?: manga ?: return
        viewModelScope.launchIO {
            val dialog = Dialog.DeleteTranslation(
                chapter = chapter,
                name = singleTitle.title.value?.displayTitle ?: chapter.chapter.name,
                sharing = downloadMaintenance.sharing(listOf(entry)),
            )
            mutableState.update { it.copy(dialog = dialog) }
        }
    }

    /** Deletes the stored translation of [chapter], keeping its download, and processes its pages live. */
    fun deleteStoredTranslation(chapter: ReaderChapter) {
        viewModelScope.launchIO {
            storedTranslations.delete(chapter, chapterTranslationStore::delete)
            withUIContext { textSession.reloadStoredPages() }
        }
    }

    fun toggleCropBorders(): Boolean {
        val isPagerType = ReadingMode.isPagerType(getMangaReadingMode())
        val binding = if (isPagerType) readerSettings.cropBorders else readerSettings.cropBordersWebtoon
        val enabled = !binding.effectiveValue
        viewModelScope.launchIO { binding.updateEntry(enabled) }
        return enabled
    }

    /**
     * Generate a filename for the given [manga] and [page]
     */
    private fun generateFilename(
        manga: Entry,
        page: ReaderPage,
    ): String {
        val chapter = page.chapter.chapter
        val filenameSuffix = " - ${page.number}"
        return StorageFileNames.buildValidFilename(
            "${manga.displayTitle} - ${chapter.name}",
            StorageFileNames.MAX_FILE_NAME_BYTES - filenameSuffix.byteSize(),
        ) + filenameSuffix
    }

    /** Whether pages the reader hasn't reached may be processed for text now, as the series' settings allow. */
    fun textProcessAheadAllowed(): Boolean {
        val settings = settingsBindings.value ?: return false
        return textProcessAhead.allows(
            onlyOnUnmeteredNetwork = settings.pageTextProcessAheadOnlyOnUnmeteredNetwork.state.value.effectiveValue,
            onlyWhileCharging = settings.pageTextProcessAheadOnlyWhileCharging.state.value.effectiveValue,
        )
    }

    fun showMenus(visible: Boolean) {
        mutableState.update { it.copy(menuVisible = visible) }
    }

    fun showLoadingDialog() {
        mutableState.update { it.copy(dialog = Dialog.Loading) }
    }

    fun openPageDialog(page: ReaderPage, menuAt: Offset? = null) {
        mutableState.update { it.copy(dialog = Dialog.PageActions(page, menuAt)) }
    }

    fun openChapterNavigationDialog() {
        mutableState.update { it.copy(dialog = Dialog.ChapterNavigation()) }
    }

    /** Opens the settings at [section], such as Reading for the reading mode button, or where they were last. */
    fun openSettingsDialog(section: ReaderSettingsSection? = null) {
        mutableState.update { it.copy(dialog = Dialog.Settings(section)) }
    }

    /** Opens the settings at the Appearance tab's image enhancement, as the reader bar's upscaling button does. */
    fun openImageEnhancementSettings() {
        mutableState.update {
            it.copy(dialog = Dialog.Settings(ReaderSettingsSection.Appearance, showsImageEnhancement = true))
        }
    }

    fun closeDialog() {
        mutableState.update { it.copy(dialog = null) }
    }

    fun setBrightnessOverlayValue(value: Int) {
        mutableState.update { it.copy(brightnessOverlayValue = value) }
    }

    /** Saves the selected page's image into the pictures folder, in a folder per series when the user wants one. */
    fun saveImage(context: PlatformContext) {
        val page = (state.value.dialog as? Dialog.PageActions)?.page
        if (page?.status != Page.State.Ready) return
        val manga = manga ?: return
        val stream = page.stream ?: return
        val folder = StorageFileNames.buildValidFilename(manga.displayTitle)
            .takeIf { readerSettings.folderPerManga.effectiveValue }
        viewModelScope.launchNonCancellable {
            val result = try {
                pageImageExport.save(context, stream, generateFilename(manga, page), folder)
                SaveImageResult.Success
            } catch (e: Throwable) {
                SaveImageResult.Error(e)
            }
            eventChannel.send(Event.SavedImage(result))
        }
    }

    /** Shares the selected page's image to an app the user picks, or puts it on the clipboard. */
    fun shareImage(context: PlatformContext, copyToClipboard: Boolean) {
        val page = (state.value.dialog as? Dialog.PageActions)?.page
        if (page?.status != Page.State.Ready) return
        val manga = manga ?: return
        val stream = page.stream ?: return
        val name = generateFilename(manga, page)
        viewModelScope.launchNonCancellable {
            try {
                if (copyToClipboard) {
                    pageImageExport.copy(context, stream, name)
                } else {
                    val message = context.stringResource(
                        MR.strings.share_page_info,
                        manga.displayTitle,
                        page.chapter.chapter.name,
                        page.number,
                    )
                    pageImageExport.share(context, stream, name, message)
                }
            } catch (e: Throwable) {
                logcat(LogPriority.ERROR, e)
            }
        }
    }

    /**
     * Sets the image of the selected page as cover and notifies the UI of the result.
     */
    fun setAsCover() {
        val page = (state.value.dialog as? Dialog.PageActions)?.page
        if (page?.status != Page.State.Ready) return
        val manga = manga ?: return
        val stream = page.stream ?: return

        viewModelScope.launchNonCancellable {
            val result = try {
                setPageAsCover(manga, stream())
                if (manga.source == LocalSource.ID || manga.favorite) {
                    SetAsCoverResult.Success
                } else {
                    SetAsCoverResult.AddToLibraryFirst
                }
            } catch (e: Exception) {
                SetAsCoverResult.Error
            }
            eventChannel.send(Event.SetCoverResult(result))
        }
    }

    private suspend fun setPageAsCover(manga: Entry, inputStream: InputStream) {
        if (manga.source == LocalSource.ID) {
            localCoverManager.update(manga.type, manga.url, inputStream)
            val _ = updateCoverLastModified(manga.id)
            return
        }

        if (manga.favorite) {
            customCoverWriter.write(manga.id, inputStream)
            val _ = updateCoverLastModified(manga.id)
        }
    }

    private suspend fun updateCoverLastModified(entryId: Long): Boolean {
        val entry = entryRepository.getEntryById(entryId) ?: return false
        return entryRepository.update(entry.copy(coverLastModified = Instant.now().toEpochMilli()))
    }

    enum class SetAsCoverResult {
        Success,
        AddToLibraryFirst,
        Error,
    }

    sealed interface SaveImageResult {
        data object Success : SaveImageResult
        class Error(val error: Throwable) : SaveImageResult
    }

    /**
     * Deletes all the pending chapters. This operation will run in a background thread and errors
     * are ignored.
     */
    // On the app scope, as the reader's own ends as it closes
    private fun deletePendingChapters() {
        appScope.launch {
            // Progress writes started before leaving may still enqueue the chapter just finished
            progressWrites.withLock {}
            downloadManager.deletePendingChapters()
        }
    }

    @Immutable
    data class State(
        val startupState: ReaderStartupState = ReaderStartupState.Loading(),
        val manga: Entry? = null,
        val viewerChapters: ViewerChapters? = null,
        val bookmarked: Boolean = false,
        val isLoadingAdjacentChapter: Boolean = false,
        /** The pager shows two pages at once where they pair, so pairing can be shifted. */
        val showsTwoPages: Boolean = false,
        val effectiveReadingMode: Int = ReadingMode.RIGHT_TO_LEFT.flagValue,
        val seriesReadingMode: Int = ReadingMode.DEFAULT.flagValue,
        val effectiveOrientation: Int = ReaderOrientation.FREE.flagValue,
        val seriesOrientation: Int = ReaderOrientation.DEFAULT.flagValue,

        val dialog: Dialog? = null,
        val menuVisible: Boolean = false,
        @IntRange(from = -100, to = 100) val brightnessOverlayValue: Int = 0,
        /** Where another device got to, offered until it is taken, dismissed or a page is turned. */
        val progressOffer: ReaderProgressOffer? = null,
    ) {
        val currentChapter: ReaderChapter?
            get() = viewerChapters?.current

        val totalPages: Int
            get() = currentChapter?.pages?.size ?: -1
    }

    internal data class InitialState(
        val mangaId: Long,
        val launchChapterId: Long,
        val chapterId: Long,
        val pageIndex: Int,
    ) {
        val hasValidArgs = mangaId != -1L && launchChapterId != -1L

        companion object {
            fun from(savedState: SavedStateHandle): InitialState {
                val launchChapterId = savedState.get<Long>("chapter") ?: -1L
                return InitialState(
                    mangaId = savedState.get<Long>("manga") ?: -1L,
                    launchChapterId = launchChapterId,
                    chapterId = savedState.get<Long>("chapter_id") ?: launchChapterId,
                    pageIndex = savedState.get<Int>("page_index")
                        ?: savedState.get<Int>("page")?.takeIf { it >= 0 }
                        ?: -1,
                )
            }
        }
    }

    sealed interface Dialog {
        data object Loading : Dialog

        /** The settings at [section]; with [showsImageEnhancement], scrolled to the image enhancement there. */
        data class Settings(
            val section: ReaderSettingsSection?,
            val showsImageEnhancement: Boolean = false,
        ) : Dialog

        /** [page]'s actions, as a menu at [menuAt], a point of the window, or as a sheet when it is null. */
        data class PageActions(val page: ReaderPage, val menuAt: Offset? = null) : Dialog
        data class ChapterNavigation(val presentation: EntryReaderNavigationPresentation? = null) : Dialog

        /** Asks before the stored translation of [chapter], shown as [name], is deleted. */
        data class DeleteTranslation(
            val chapter: ReaderChapter,
            val name: String,
            val sharing: DownloadSharing,
        ) : Dialog
    }

    sealed interface Event {
        data object ReloadViewerChapters : Event

        /** The chapter on screen has a stored translation to show. */
        data object StoredTranslationOpened : Event
        data class TranslationSpeechFailed(val failure: ShortFormSpeechFailure) : Event
        data class SetCoverResult(val result: SetAsCoverResult) : Event

        data class SavedImage(val result: SaveImageResult) : Event
    }

    /** A page change waiting to be saved. [observedAt] is when the page was shown, in epoch milliseconds. */
    private class PendingChapterProgress(val chapter: ReaderChapter, val page: ReaderPage, val observedAt: Long)
}

private val PROGRESS_SAVE_DELAY = 2.seconds

private val EntryProgressState?.savedPage: Int
    get() = this?.resumePageIndex?.toInt() ?: 0

private val <T> ViewerSettingBinding<T>.effectiveValue: T
    get() = state.value.effectiveValue
