package app.katari.entry.interactions.book.reader

import app.katari.book.api.BookContentDescriptor
import app.katari.entry.interactions.book.content.BookContentSession
import app.katari.entry.interactions.book.download.BookDownloadCache
import app.katari.entry.interactions.book.preparation.BookContentPreparer
import app.katari.entry.interactions.book.preparation.BookContentPreparerRegistry
import app.katari.entry.interactions.book.preparation.BookOpeningProgress
import app.katari.entry.interactions.book.preparation.BookPreparationResult
import app.katari.entry.interactions.book.preparation.BookPublicationResource
import app.katari.entry.interactions.book.preparation.BookPublicationResourceLoader
import app.katari.entry.interactions.book.preparation.PreparedBookPublication
import app.katari.entry.interactions.book.processor.BookReaderProcessor
import app.katari.entry.interactions.book.processor.BookReaderProcessorRegistry
import app.katari.entry.interactions.book.processor.BookReaderRequest
import app.katari.entry.interactions.book.publication.BookLocator
import app.katari.entry.interactions.book.publication.BookPublication
import app.katari.entry.interactions.book.publication.BookPublicationModel
import app.katari.entry.interactions.book.publication.BookPublicationModelDescriptor
import app.katari.entry.interactions.book.publication.BookResource
import app.katari.entry.interactions.book.state.BookProgressLocatorCodec
import app.katari.entry.interactions.viewer.arrival.ChapterDownloadConsent
import eu.kanade.tachiyomi.source.entry.BookResourceCatalog
import eu.kanade.tachiyomi.source.entry.BookResourceLocation
import eu.kanade.tachiyomi.source.entry.BookSourceResource
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import okhttp3.OkHttpClient
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryProgressState
import kotlin.test.assertIs

internal abstract class BookReaderSessionFixture {
    protected fun entry(): Entry = Entry.create().copy(
        id = 1L,
        source = 9L,
        url = "/book",
        title = "Book",
        type = EntryType.BOOK,
    )

    protected fun chapter(): EntryChapter = EntryChapter.create().copy(
        id = 10L,
        entryId = 1L,
        url = "/chapter.html",
        name = "Chapter",
    )

    protected fun bookProgress(
        locator: BookLocator,
        completed: Boolean,
    ) = EntryProgressState(
        entryId = entry().id,
        chapterId = chapter().id,
        contentKey = "volume-1",
        resourceKey = "chapter.html",
        locator = BookProgressLocatorCodec.encode(locator),
        completed = completed,
    )

    protected suspend fun openWithProgress(
        chapter: EntryChapter,
        progress: EntryProgressState,
        preparedPublication: PreparedBookPublication = TestPublicationSession(
            readingOrder = listOf(
                BookResource(
                    id = "chapter-1.xhtml",
                    mediaType = "application/xhtml+xml",
                    title = null,
                ),
            ),
        ),
    ): OpenedBookReaderSession {
        val entry = entry()
        val source = mockk<UnifiedSource> {
            every { id } returns entry.source
            every { name } returns "Source"
            coEvery { getMedia(any(), any()) } returns EntryMedia.Book(
                descriptor = BookContentDescriptor("text/html"),
                publicationKeyOverride = "volume-1",
                catalog = BookResourceCatalog(
                    resources = listOf(
                        BookSourceResource(
                            id = "chapter.html",
                            location = BookResourceLocation.InlineBytes(byteArrayOf(1)),
                        ),
                    ),
                ),
                initialResourceId = "chapter.html",
            )
        }
        val preparer = SessionFactoryTestPreparer(preparedPublication)
        val reader = SessionFactoryTestReaderProcessor(preparedPublication.model.descriptor)
        val factory = BookReaderSessionFactory(
            entryRepository = mockk {
                coEvery { getEntryById(entry.id) } returns entry
            },
            entryChapterRepository = mockk {
                coEvery { getChapterById(chapter.id) } returns chapter
            },
            entryProgressRepository = mockk {
                coEvery { get(entry.id, "volume-1", "chapter.html") } returns progress
                coEvery { getByEntryId(entry.id) } returns emptyList()
            },
            sourceManager = mockk {
                every { get(entry.source) } returns source
            },
            preparerRegistry = BookContentPreparerRegistry(listOf(preparer)),
            readerProcessorRegistry = BookReaderProcessorRegistry(listOf(reader)),
            networkHelper = mockk {
                every { client } returns mockk<OkHttpClient>()
            },
            connectivity = mockk(),
            files = mockk(relaxed = true),
            materializationStore = mockk(relaxed = true),
            downloadCache = emptyDownloadCache(),
            mediaSession = mockk(relaxed = true),
            sourceErrors = mockk(relaxed = true),
            missingSources = mockk(),
            arrivals = mockk(relaxed = true),
            context = mockk(relaxed = true),
        )

        return assertIs<BookReaderOpenResult.Success>(
            factory.open(BookReaderRequest(entry.id, chapter.id), reader.id, ChapterDownloadConsent.NOT_ASKED),
        ).session
    }

    protected fun emptyDownloadCache(): BookDownloadCache {
        val cache = mockk<BookDownloadCache>()
        coEvery { cache.getVerified(any()) } returns null
        coEvery { cache.findVerifiedOnDisk(any(), any()) } returns null
        every { cache.isDamaged(any()) } returns false
        return cache
    }
}
internal class SessionFactoryTestPreparer(
    private val preparedPublication: PreparedBookPublication,
) : BookContentPreparer {
    override val id = "test.prose-preparer"
    override val outputModel = preparedPublication.model.descriptor

    override fun supports(descriptor: BookContentDescriptor): Boolean =
        descriptor.format == "text/html"

    override suspend fun prepare(
        content: BookContentSession,
        onProgress: (BookOpeningProgress) -> Unit,
    ): BookPreparationResult =
        BookPreparationResult.Success(preparedPublication)
}

internal class SessionFactoryTestReaderProcessor(
    private val supportedModel: BookPublicationModelDescriptor = TEST_BOOK_MODEL_DESCRIPTOR,
) : BookReaderProcessor {
    override val id = "test.prose-reader"
    override val displayName = "Test prose"

    override fun supports(model: BookPublicationModelDescriptor): Boolean = model == supportedModel
}

internal class TestPublicationSession(
    readingOrder: List<BookResource> = emptyList(),
) : PreparedBookPublication {
    override val model = TestBookPublicationModel
    override val resourceLoader = TestBookPublicationResourceLoader
    override val publication = BookPublication(
        id = "book",
        revision = "1",
        title = "Book",
        languages = emptyList(),
        readingDirection = null,
        readingOrder = readingOrder,
        navigation = emptyList(),
    )
    override fun validate(locator: BookLocator): Boolean = true

    override fun close() = Unit
}

internal class MigratingPublicationSession(
    private val targetLocator: BookLocator,
) : PreparedBookPublication {
    override val model = TestBookPublicationModel
    override val resourceLoader = TestBookPublicationResourceLoader
    override val publication = BookPublication(
        id = "target-book",
        revision = "1",
        title = "Target Book",
        languages = emptyList(),
        readingDirection = null,
        readingOrder = emptyList(),
        navigation = emptyList(),
    )

    override fun validate(locator: BookLocator): Boolean = locator.resourceId == targetLocator.resourceId

    override suspend fun reconcileMigratedLocator(locator: BookLocator): BookLocator = targetLocator

    override fun close() = Unit
}

internal class LocatorRestorationPublicationSession(
    private val validResourceId: String,
    private val reconcile: suspend (BookLocator) -> BookLocator?,
) : PreparedBookPublication {
    override val model = TestBookPublicationModel
    override val resourceLoader = TestBookPublicationResourceLoader
    override val publication = BookPublication(
        id = "locator-restoration-book",
        revision = "1",
        title = "Locator Restoration Book",
        languages = emptyList(),
        readingDirection = null,
        readingOrder = listOf(BookResource(validResourceId, "application/xhtml+xml", null)),
        navigation = emptyList(),
    )

    override fun validate(locator: BookLocator): Boolean = locator.resourceId == validResourceId

    override suspend fun reconcileMigratedLocator(locator: BookLocator): BookLocator? = reconcile(locator)

    override fun close() = Unit
}

internal val TEST_BOOK_MODEL_DESCRIPTOR = BookPublicationModelDescriptor("test.book")

internal object TestBookPublicationModel : BookPublicationModel {
    override val descriptor = TEST_BOOK_MODEL_DESCRIPTOR
}

internal object TestBookPublicationResourceLoader : BookPublicationResourceLoader {
    override suspend fun load(
        resourceId: String,
        acceptedMediaTypes: Set<String>,
        maxBytes: Int,
    ): Result<BookPublicationResource> = Result.failure(
        IllegalArgumentException("No test BOOK resource $resourceId"),
    )
}
