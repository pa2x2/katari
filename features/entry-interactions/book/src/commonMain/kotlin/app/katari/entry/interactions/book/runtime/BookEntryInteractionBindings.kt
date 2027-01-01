package app.katari.entry.interactions.book.runtime

import app.katari.core.platform.PlatformContext
import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.book.content.BookMaterializationStore
import app.katari.entry.interactions.book.document.reader.settings.BookDocumentReaderPreferences
import app.katari.entry.interactions.book.download.BookDownloadCache
import app.katari.entry.interactions.book.media.session.BookMediaSessionProcessor
import app.katari.entry.interactions.book.navigation.BookChapterNavigationResolver
import app.katari.entry.interactions.book.preparation.BookContentPreparerRegistry
import app.katari.entry.interactions.book.processor.BookReaderProcessorPreferences
import app.katari.entry.interactions.book.processor.BookReaderProcessorRegistry
import app.katari.entry.interactions.book.processor.BookReaderProcessorSelectionCoordinator
import app.katari.entry.interactions.book.reader.BookReaderHostResolver
import app.katari.entry.interactions.book.reader.BookReaderSessionFactory
import app.katari.entry.interactions.book.reader.BookReaderSessionRegistry
import app.katari.entry.interactions.media.EntryMediaSessionProcessor
import app.katari.entry.interactions.media.session.EntryMediaSessionEventSink
import app.katari.entry.interactions.runtime.EntryTypeKey
import app.katari.entry.interactions.viewer.arrival.ChapterArrivals
import app.katari.entry.interactions.viewer.missingsource.ViewedMissingSources
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.core.common.storage.StorageFileResolver
import tachiyomi.domain.entry.interactor.GetEntryWithChapters
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.source.service.SourceErrorMessages
import tachiyomi.domain.source.service.SourceManager

/**
 * The book reader's services: reader sessions and choosing the reader that opens a book. The settings, preferences and
 * reader registry they read are in [BookEntryTypeBindings], publication preparation and downloads in
 * [BookPreparationBindings] and [BookDownloadBindings], and how each platform decodes a book's pictures and fonts in
 * `BookAndroidResourceDecodingBindings` and `BookDesktopResourceDecodingBindings`.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object BookEntryInteractionBindings {
    @Provides
    @SingleIn(AppScope::class)
    internal fun mediaSessionProcessor(sink: EntryMediaSessionEventSink): BookMediaSessionProcessor =
        BookMediaSessionProcessor(sink)

    @Provides
    @IntoMap
    @EntryTypeKey(EntryType.BOOK)
    internal fun mediaSession(processor: BookMediaSessionProcessor): EntryMediaSessionProcessor = processor

    @Provides
    @SingleIn(AppScope::class)
    internal fun readerSessionRegistry(): BookReaderSessionRegistry = BookReaderSessionRegistry()

    @Provides
    @SingleIn(AppScope::class)
    internal fun chapterNavigationResolver(getEntryWithChapters: GetEntryWithChapters): BookChapterNavigationResolver =
        BookChapterNavigationResolver(getEntryWithChapters)

    @Provides
    @SingleIn(AppScope::class)
    internal fun processorSelectionCoordinator(
        registry: BookReaderProcessorRegistry,
        preferences: BookReaderProcessorPreferences,
    ): BookReaderProcessorSelectionCoordinator = BookReaderProcessorSelectionCoordinator(
        registry = registry,
        preferences = preferences,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun readerHostResolver(
        sessionFactory: BookReaderSessionFactory,
        preparerRegistry: BookContentPreparerRegistry,
        selectionCoordinator: BookReaderProcessorSelectionCoordinator,
    ): BookReaderHostResolver = BookReaderHostResolver(
        sessionFactory = sessionFactory,
        preparerRegistry = preparerRegistry,
        selectionCoordinator = selectionCoordinator,
    )

    @Provides
    @SingleIn(AppScope::class)
    internal fun readerSessionFactory(
        entryRepository: EntryRepository,
        entryChapterRepository: EntryChapterRepository,
        entryProgressRepository: EntryProgressRepository,
        sourceManager: SourceManager,
        preparerRegistry: BookContentPreparerRegistry,
        readerProcessorRegistry: BookReaderProcessorRegistry,
        networkHelper: NetworkHelper,
        connectivity: NetworkConnectivity,
        files: StorageFileResolver,
        materializationStore: BookMaterializationStore,
        downloadCache: BookDownloadCache,
        mediaSession: BookMediaSessionProcessor,
        sourceErrors: SourceErrorMessages,
        missingSources: ViewedMissingSources,
        arrivals: ChapterArrivals,
        context: PlatformContext,
        documentReaderPreferences: BookDocumentReaderPreferences,
    ): BookReaderSessionFactory = BookReaderSessionFactory(
        entryRepository = entryRepository,
        entryChapterRepository = entryChapterRepository,
        entryProgressRepository = entryProgressRepository,
        sourceManager = sourceManager,
        preparerRegistry = preparerRegistry,
        readerProcessorRegistry = readerProcessorRegistry,
        networkHelper = networkHelper,
        connectivity = connectivity,
        files = files,
        materializationStore = materializationStore,
        downloadCache = downloadCache,
        mediaSession = mediaSession,
        sourceErrors = sourceErrors,
        missingSources = missingSources,
        arrivals = arrivals,
        context = context,
        textRules = { documentReaderPreferences.textRules.get() },
    )
}
