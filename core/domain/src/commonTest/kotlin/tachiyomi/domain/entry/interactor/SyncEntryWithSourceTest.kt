package tachiyomi.domain.entry.interactor

import eu.kanade.tachiyomi.source.entry.ChapterAccess
import eu.kanade.tachiyomi.source.entry.ChapterKind
import eu.kanade.tachiyomi.source.entry.ChapterNumberRecognitionSource
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryPageResult
import eu.kanade.tachiyomi.source.entry.EntryReadingMode
import eu.kanade.tachiyomi.source.entry.EntryRefresh
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.MergedEntrySource
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SEntryChapterGroup
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import io.kotest.matchers.shouldBe
import io.mockk.CapturingSlot
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.InMemoryPreferenceStore
import tachiyomi.domain.chapter.model.NoChaptersException
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.model.EntryChapterGroup
import tachiyomi.domain.entry.model.EntryProgressLocator
import tachiyomi.domain.entry.model.EntryProgressState
import tachiyomi.domain.entry.repository.EntryChapterGroupRepository
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.entry.repository.EntryProgressRepository
import tachiyomi.domain.entry.repository.EntryRepository
import tachiyomi.domain.entry.repository.EntrySourceSyncRepository
import tachiyomi.domain.entry.service.ChapterListWalkLocks
import tachiyomi.domain.entry.service.EntryMetadataChangeNotifier
import tachiyomi.domain.entry.service.nextupdate.FetchInterval
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.domain.source.service.SourceManager

class SyncEntryWithSourceTest {

    @Test
    fun `empty non-capable source list preserves stored chapters`() = runTest {
        val entry = entry()
        val repository = chapterRepository(listOf(chapter(id = 1L)))
        val sync = sync(TestSource(chapters = emptyList()), repository = repository)

        val error = runCatching { sync(entry, fetchDetails = false) }.exceptionOrNull()

        (error is NoChaptersException) shouldBe true
        coVerify(exactly = 0) { val _ = repository.applySourceSync(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `partial progress wins over an unstarted duplicate with the current url`() = runTest {
        val existing = listOf(
            chapter(id = 1L, url = "/old", sourceOrder = 0L),
            chapter(id = 2L, url = "/current", sourceOrder = 0L),
        )
        val source = TestSource(chapters = listOf(sourceChapter(url = "/current")))
        val removed = slot<List<Long>>()
        val repository = chapterRepository(existing, removed = removed)
        val progressRepository = mockk<EntryProgressRepository>(relaxed = true) {
            coEvery { getByEntryId(1L) } returns listOf(
                EntryProgressState(
                    entryId = 1L,
                    chapterId = 1L,
                    resourceKey = "/old",
                    locator = EntryProgressLocator(kind = "page", position = 4L, extent = 20L),
                    locatorUpdatedAt = 100L,
                ),
            )
        }

        val _ = sync(
            source = source,
            repository = repository,
            progressRepository = progressRepository,
        )(entry(), fetchDetails = false)

        removed.captured shouldBe listOf(2L)
        coVerify(exactly = 1) {
            progressRepository.rekey(
                entryId = 1L,
                chapterId = 1L,
                oldContentKey = "",
                oldResourceKey = "/old",
                newContentKey = "",
                newResourceKey = "/current",
            )
        }
    }

    @Test
    fun `listed chapters sharing a place keep their rows and read marks`() = runTest {
        // As sync stores the chapters it brings to an entry no refresh has placed yet
        val existing = listOf(
            chapter(id = 1L, url = "/1", name = "Chapter 1", chapterNumber = 1.0, read = true),
            chapter(id = 2L, url = "/2", name = "Chapter 2", chapterNumber = 2.0, read = true),
            chapter(id = 3L, url = "/3", name = "Chapter 3", chapterNumber = 3.0),
        )
        val source = TestSource(
            chapters = listOf(
                sourceChapter(url = "/3", name = "Chapter 3", number = "3"),
                sourceChapter(url = "/2", name = "Chapter 2", number = "2"),
                sourceChapter(url = "/1", name = "Chapter 1", number = "1"),
            ),
        )
        val removed = slot<List<Long>>()
        val updates = slot<List<EntryChapter>>()
        val inserts = slot<List<EntryChapter>>()
        val repository = chapterRepository(existing, removed = removed, updated = updates, inserted = inserts)

        val _ = sync(source, repository = repository)(entry(), fetchDetails = false)

        removed.captured shouldBe emptyList()
        inserts.captured shouldBe emptyList()
        updates.captured.filter(EntryChapter::read).map(EntryChapter::id).toSet() shouldBe setOf(1L, 2L)
    }

    @Test
    fun `backfilled chapter does not steal state when source urls also change`() = runTest {
        val existing = listOf(
            chapter(id = 1L, url = "/old-episode-1", name = "Episode 1", chapterNumber = 1.0, sourceOrder = 0L),
            chapter(
                id = 3L,
                url = "/old-episode-3",
                name = "Episode 3",
                chapterNumber = 2.0,
                sourceOrder = 1L,
                read = true,
            ),
        )
        val source = TestSource(
            chapters = listOf(
                sourceChapter(url = "/episode-1", name = "Episode 1", number = "1"),
                sourceChapter(url = "/episode-2", name = "Episode 2", number = "2"),
                sourceChapter(url = "/episode-3", name = "Episode 3", number = "3"),
            ),
        )
        val updates = slot<List<EntryChapter>>()
        val inserts = slot<List<EntryChapter>>()
        val repository = chapterRepository(existing, updated = updates, inserted = inserts)

        val _ = sync(source, repository = repository)(entry(), fetchDetails = false)

        updates.captured.single { it.id == 3L }.run {
            url shouldBe "/episode-3"
            chapterNumber shouldBe 3.0
            read shouldBe true
        }
        inserts.captured.single().run {
            url shouldBe "/episode-2"
            read shouldBe false
        }
    }

    @Test
    fun `a chapter sharing its name with one still listed is new and leaves that one read`() = runTest {
        val existing =
            listOf(chapter(id = 1L, url = "/group-a/5", name = "Chapter 5", chapterNumber = 5.0, read = true))
        val source = TestSource(
            chapters = listOf(
                sourceChapter(url = "/group-b/5", name = "Chapter 5", number = "5"),
                sourceChapter(url = "/group-a/5", name = "Chapter 5", number = "5"),
            ),
        )
        val updates = slot<List<EntryChapter>>()
        val inserts = slot<List<EntryChapter>>()
        val repository = chapterRepository(existing, updated = updates, inserted = inserts)

        val _ = sync(source, repository = repository)(entry(), fetchDetails = false)

        updates.captured.single().run {
            url shouldBe "/group-a/5"
            read shouldBe true
        }
        inserts.captured.single().run {
            url shouldBe "/group-b/5"
            read shouldBe false
        }
    }

    @Test
    fun `chapters keep their state when one put between them moves their urls`() = runTest {
        val existing = listOf(
            chapter(id = 2L, url = "/2", name = "Finale", chapterNumber = 2.0, sourceOrder = 0L, read = true),
            chapter(id = 1L, url = "/1", name = "Pilot", chapterNumber = 1.0, sourceOrder = 1L),
        )
        val source = TestSource(
            chapters = listOf(
                sourceChapter(url = "/3", name = "Finale", number = "3"),
                sourceChapter(url = "/2", name = "Interlude", number = "2"),
                sourceChapter(url = "/1", name = "Pilot", number = "1"),
            ),
        )
        val updates = slot<List<EntryChapter>>()
        val inserts = slot<List<EntryChapter>>()
        val repository = chapterRepository(existing, updated = updates, inserted = inserts)

        val _ = sync(source, repository = repository)(entry(), fetchDetails = false)

        updates.captured.single { it.read }.url shouldBe "/3"
        inserts.captured.single().url shouldBe "/2"
    }

    @Test
    fun `first chapter sync after library addition keeps the back catalogue out of updates`() = runTest {
        val insertedChapters = slot<List<EntryChapter>>()
        val chapterRepository = chapterRepository(emptyList(), inserted = insertedChapters)
        coEvery { chapterRepository.getChaptersByEntryIdAwait(1L, true) } answers {
            insertedChapters.captured.map { it.copy(id = 10L) }
        }
        val entryRepository = mockEntryRepository()
        val updatedEntries = mutableListOf<Entry>()
        coEvery { entryRepository.update(capture(updatedEntries)) } returns true

        val result = sync(
            source = TestSource(chapters = listOf(sourceChapter())),
            repository = chapterRepository,
            entryRepository = entryRepository,
            now = { 1000L },
        )(
            entry().copy(favorite = true, dateAdded = 900L),
            fetchDetails = false,
        )

        insertedChapters.captured.single().dateFetch shouldBe 900L
        updatedEntries.last().dateAdded shouldBe 900L
        result.insertedChapters shouldBe emptyList()
    }

    @Test
    fun `first listing of an entry holding chapters from another device reports only newer ones`() = runTest {
        // Another device synced the list it had, chapter 2: chapter 3 came out since, and chapter 1 is older
        val stored =
            chapter(id = 1L, url = "/2", name = "Chapter 2", chapterNumber = 2.0, sourceOrder = 0L, read = true)
        val insertedChapters = slot<List<EntryChapter>>()
        val chapterRepository = chapterRepository(listOf(stored), inserted = insertedChapters)
        coEvery { chapterRepository.getChaptersByEntryIdAwait(1L, true) } answers {
            listOf(stored) + insertedChapters.captured.mapIndexed { index, chapter -> chapter.copy(id = 10L + index) }
        }
        val entryRepository = mockEntryRepository()
        val updatedEntries = mutableListOf<Entry>()
        coEvery { entryRepository.update(capture(updatedEntries)) } returns true

        val result = sync(
            source = TestSource(
                chapters = listOf(
                    sourceChapter(url = "/3", name = "Chapter 3", number = "3"),
                    sourceChapter(url = "/2", name = "Chapter 2", number = "2"),
                    sourceChapter(url = "/1", name = "Chapter 1", number = "1"),
                ),
            ),
            repository = chapterRepository,
            entryRepository = entryRepository,
            now = { 1000L },
        )(
            entry().copy(favorite = true, dateAdded = 900L),
            fetchDetails = false,
        )

        insertedChapters.captured.associate { it.url to it.dateFetch } shouldBe mapOf("/3" to 1000L, "/1" to 900L)
        result.insertedChapters.map(EntryChapter::url) shouldBe listOf("/3")
        updatedEntries.last().dateAdded shouldBe 900L
    }

    @Test
    fun `renaming and removing chapters leaves the time the latest was found`() = runTest {
        val stored = listOf(
            chapter(id = 1L, url = "/2", name = "Chapter 2", chapterNumber = 2.0),
            chapter(id = 2L, url = "/1", name = "Chapter 1", chapterNumber = 1.0, sourceOrder = 1L),
        )
        val entryRepository = mockEntryRepository()
        val updatedEntries = mutableListOf<Entry>()
        coEvery { entryRepository.update(capture(updatedEntries)) } returns true

        val result = sync(
            source = TestSource(chapters = listOf(sourceChapter(url = "/2", name = "Chapter 2: Title", number = "2"))),
            repository = chapterRepository(stored),
            entryRepository = entryRepository,
            now = { 1000L },
        )(
            entry().copy(favorite = true, dateAdded = 100L, lastUpdate = 500L, fetchInterval = 7),
            fetchDetails = false,
        )

        result.updatedChapters shouldBe 1
        result.removedChapterIds shouldBe listOf(2L)
        updatedEntries.map(Entry::lastUpdate).toSet() - 500L shouldBe emptySet()
    }

    @Test
    fun `a chapter that opens at its source reaches updates, and a new locked one waits until it opens`() = runTest {
        val stored = listOf(
            chapter(id = 1L, url = "/1", name = "Chapter 1", chapterNumber = 1.0, sourceOrder = 1L, read = true),
            chapter(id = 2L, url = "/2", name = "Chapter 2", chapterNumber = 2.0).copy(access = ChapterAccess.Locked),
        )
        val updated = slot<List<EntryChapter>>()
        val inserted = slot<List<EntryChapter>>()
        val repository = chapterRepository(stored, updated = updated, inserted = inserted)
        coEvery { repository.getChaptersByEntryIdAwait(1L, true) } answers {
            stored + inserted.captured.mapIndexed { index, chapter -> chapter.copy(id = 10L + index) }
        }

        val result = sync(
            source = TestSource(
                chapters = listOf(
                    sourceChapter(url = "/3", name = "Chapter 3", number = "3")
                        .apply { access = ChapterAccess.Locked },
                    sourceChapter(url = "/2", name = "Chapter 2", number = "2"),
                    sourceChapter(url = "/1", name = "Chapter 1", number = "1"),
                ),
            ),
            repository = repository,
            now = { 1000L },
        )(
            entry().copy(favorite = true, dateAdded = 900L),
            fetchDetails = false,
        )

        result.insertedChapters.map(EntryChapter::url) shouldBe listOf("/2")
        updated.captured.single { it.id == 2L }.dateFetch shouldBe 1000L
    }

    @Test
    fun `first chapters of a season its source just added reach updates`() = runTest {
        val insertedChapters = slot<List<EntryChapter>>()
        val chapterRepository = chapterRepository(emptyList(), inserted = insertedChapters)
        coEvery { chapterRepository.getChaptersByEntryIdAwait(1L, true) } answers {
            insertedChapters.captured.map { it.copy(id = 10L) }
        }
        val entryRepository = mockEntryRepository()
        val updatedEntries = mutableListOf<Entry>()
        coEvery { entryRepository.update(capture(updatedEntries), any()) } returns true
        val season = entry().copy(favorite = true, dateAdded = 900L)

        val _ = sync(
            source = TestSource(chapters = listOf(sourceChapter())),
            repository = chapterRepository,
            entryRepository = entryRepository,
            now = { 1000L },
        ).syncStrictly(
            entry = season,
            profileId = season.profileId,
            updateLibraryTitles = false,
            fetchDetails = false,
            firstFetchIsBackCatalogue = false,
        )

        insertedChapters.captured.single().dateFetch shouldBe 1000L
        updatedEntries.last().dateAdded shouldBe 900L
    }

    @Test
    fun `an entry its details first show to be merged is asked for its members, never its chapters`() = runTest {
        val source = MergedOnDetailsSource()
        val sync = sync(source)

        val result = sync(entry(), fetchDetails = true)

        result.mergedEntries.orEmpty().map { it.url } shouldBe listOf("/member")
        source.chapterRequests shouldBe 0
    }

    @Test
    fun `a refresh with no art that hands the stored chapters back keeps the art and the chapter metadata`() = runTest {
        val stored = chapter(id = 1L).copy(summary = "Recap", previewUrl = "/still.jpg", kind = ChapterKind.FILLER)
        val repository = chapterRepository(listOf(stored))
        val entryRepository = mockEntryRepository()
        val updatedEntries = mutableListOf<Entry>()
        coEvery { entryRepository.update(capture(updatedEntries)) } returns true

        val _ = sync(DetailsWithoutArtSource(), repository = repository, entryRepository = entryRepository)(
            entry().copy(backgroundUrl = "/art.jpg"),
            fetchDetails = true,
        )

        updatedEntries.single().run {
            description shouldBe "Updated"
            backgroundUrl shouldBe "/art.jpg"
        }
        coVerify(exactly = 0) { val _ = repository.applySourceSync(any(), any(), any(), any(), any(), any()) }
    }

    @Test
    fun `a refresh of a local title drops what its files no longer say and keeps what they still do`() = runTest {
        val entryRepository = mockEntryRepository()
        val updatedEntries = mutableListOf<Entry>()
        coEvery { entryRepository.update(capture(updatedEntries)) } returns true

        val _ = sync(DetailsWithoutArtSource(), entryRepository = entryRepository)(
            entry().copy(
                source = LOCAL_SOURCE_ID,
                // As its files still have it
                description = "Updated",
                author = "Author",
                genre = listOf("Drama"),
                backgroundUrl = "/art.jpg",
                suggestedReadingMode = EntryReadingMode.LONG_STRIP,
            ),
            fetchChapters = false,
        )

        updatedEntries.single().run {
            description shouldBe "Updated"
            listOf(author, genre, backgroundUrl, suggestedReadingMode) shouldBe listOf(null, null, null, null)
        }
    }

    @Test
    fun `a season listed by its series keeps its listed name when its details name the series`() = runTest {
        // The stored title is "Season 1"; the refresh starts from a snapshot that may predate the listing naming it
        suspend fun storedTitleAfterDetails(snapshotTitle: String, listedBySourceMerge: Boolean): String {
            var storedTitle = "Season 1"
            val repository = mockk<EntryRepository>(
                relaxed = true,
                moreInterfaces = arrayOf(EntrySourceSyncRepository::class),
            ) {
                this as EntrySourceSyncRepository
                coEvery { hasStoredChildren(1L) } returns true
                coEvery { isListedBySourceMerge(1L, any()) } returns listedBySourceMerge
                coEvery { updateFromSourceSync(any(), any(), any(), any()) } answers {
                    if (arg(2)) storedTitle = firstArg<Entry>().title
                    firstArg<Entry>().copy(title = storedTitle)
                }
            }
            val _ = sync(SeriesTitledDetailsSource(), entryRepository = repository)(
                entry().copy(title = snapshotTitle),
                fetchChapters = false,
            )
            return storedTitle
        }

        storedTitleAfterDetails(snapshotTitle = "Season 1", listedBySourceMerge = true) shouldBe "Season 1"
        storedTitleAfterDetails(snapshotTitle = "Series", listedBySourceMerge = true) shouldBe "Season 1"
        storedTitleAfterDetails(snapshotTitle = "Season 1", listedBySourceMerge = false) shouldBe "Series"
    }

    @Test
    fun `a group renamed by a refresh that changes no chapter is stored`() = runTest {
        val existing = listOf(chapter(id = 1L).copy(groupKey = "v1", groupPosition = 0))
        val groups = StoredChapterGroups(EntryChapterGroup(entryId = 1L, key = "v1", title = "Volume 1", position = 0))
        val source = TestSource(
            chapters = listOf(sourceChapter().apply { group = "v1" }),
            groups = listOf(SEntryChapterGroup.create(key = "v1", title = "Volume 1: Awakening")),
        )
        val updates = slot<List<EntryChapter>>()

        val _ = sync(source, repository = chapterRepository(existing, updated = updates), groupRepository = groups)(
            entry(),
            fetchDetails = false,
        )

        updates.captured shouldBe emptyList()
        groups.getByEntryId(1L) shouldBe
            listOf(EntryChapterGroup(entryId = 1L, key = "v1", title = "Volume 1: Awakening", position = 0))
    }

    @Test
    fun `only a number the source doesn't know is read from the chapter's name`() = runTest {
        val source = object :
            UnifiedSource by TestSource(
                chapters = listOf(
                    sourceChapter(url = "/letter", name = "Chapter 12", number = "12a"),
                    sourceChapter(url = "/unknown", name = "Chapter 7", number = SEntryChapter.UNKNOWN_NUMBER),
                    sourceChapter(url = "/unnumbered", name = "Side story 3", number = null),
                ),
            ),
            ChapterNumberRecognitionSource {}
        val inserted = slot<List<EntryChapter>>()

        val _ = sync(source, repository = chapterRepository(emptyList(), inserted = inserted))(
            entry(),
            fetchDetails = false,
        )

        inserted.captured.map { Triple(it.url, it.chapterNumber, it.numberText) } shouldBe listOf(
            Triple("/letter", 12.1, "12a"),
            Triple("/unknown", 7.0, null),
            Triple("/unnumbered", -1.0, null),
        )
    }

    private fun sync(
        source: UnifiedSource,
        repository: EntryChapterRepository = chapterRepository(emptyList()),
        groupRepository: EntryChapterGroupRepository = StoredChapterGroups(),
        progressRepository: EntryProgressRepository = mockk(relaxed = true),
        entryRepository: EntryRepository = mockEntryRepository(),
        libraryPreferences: LibraryPreferences = LibraryPreferences(InMemoryPreferenceStore()),
        fetchInterval: FetchInterval = mockFetchInterval(),
        metadataChangeNotifier: EntryMetadataChangeNotifier = mockk(relaxed = true),
        now: () -> Long = { 1000L },
    ): SyncEntryWithSource {
        val sourceManager = mockk<SourceManager> {
            every { get(any<Long>()) } returns source
        }
        return SyncEntryWithSource(
            entryRepository = entryRepository,
            entryChapterRepository = repository,
            entryChapterGroupRepository = groupRepository,
            entryProgressRepository = progressRepository,
            sourceManager = sourceManager,
            libraryPreferences = libraryPreferences,
            fetchInterval = fetchInterval,
            metadataChangeNotifier = metadataChangeNotifier,
            entryChapterListWalkRepository = InMemoryChapterListWalks(),
            chapterListWalkScheduler = mockk(relaxed = true),
            walkLocks = ChapterListWalkLocks(),
            now = now,
        )
    }

    private fun mockEntryRepository(): EntryRepository = mockk(relaxed = true) {
        coEvery { update(any()) } returns true
    }

    private fun mockFetchInterval(): FetchInterval = mockk {
        coEvery { update(any(), any(), any(), any(), any()) } answers { firstArg() }
    }

    // Runs the sync's in-transaction writes and gives inserted chapters ids, like the real repository
    private fun chapterRepository(
        chapters: List<EntryChapter>,
        removed: CapturingSlot<List<Long>> = slot(),
        updated: CapturingSlot<List<EntryChapter>> = slot(),
        inserted: CapturingSlot<List<EntryChapter>> = slot(),
    ): EntryChapterRepository = mockk(relaxed = true) {
        coEvery { getChaptersByEntryIdAwait(1L, false) } returns chapters
        coEvery { getChaptersByEntryIdAwait(1L, true) } returns chapters
        coEvery {
            applySourceSync(capture(removed), capture(updated), capture(inserted), any(), any(), any())
        } coAnswers {
            arg<suspend () -> Unit>(4).invoke()
            inserted.captured.mapIndexed { index, chapter -> chapter.copy(id = 10L + index) }
                .also { arg<suspend (List<EntryChapter>) -> Unit>(5).invoke(it) }
        }
    }

    private fun entry(): Entry = Entry.create().copy(
        id = 1L,
        source = 1L,
        title = "Entry",
        type = EntryType.MANGA,
    )

    private fun chapter(
        id: Long,
        url: String = "/chapter",
        name: String = "Chapter 1",
        chapterNumber: Double = 1.0,
        sourceOrder: Long = 0L,
        read: Boolean = false,
    ): EntryChapter = EntryChapter.create().copy(
        id = id,
        entryId = 1L,
        url = url,
        name = name,
        chapterNumber = chapterNumber,
        sourceOrder = sourceOrder,
        read = read,
    )

    private fun sourceChapter(
        url: String = "/chapter",
        name: String = "Chapter 1",
        number: String? = "1",
    ): SEntryChapter = SEntryChapter.create().apply {
        this.url = url
        this.name = name
        this.number = number
    }
}

private class StoredChapterGroups(vararg groups: EntryChapterGroup) : EntryChapterGroupRepository {
    private var stored = groups.toList()

    override fun subscribe(entryIds: List<Long>): Flow<List<EntryChapterGroup>> =
        flowOf(stored.filter { it.entryId in entryIds })

    override suspend fun getByEntryId(entryId: Long): List<EntryChapterGroup> = stored.filter { it.entryId == entryId }

    override suspend fun getByEntryIds(entryIds: List<Long>): List<EntryChapterGroup> =
        stored.filter { it.entryId in entryIds }

    override suspend fun replace(entryId: Long, groups: List<EntryChapterGroup>) {
        stored = stored.filterNot { it.entryId == entryId } + groups
    }
}

// Like a source whose merged entries have no chapter list at all: asking for one fails
private class MergedOnDetailsSource : MergedEntrySource {
    var chapterRequests = 0

    override val id: Long = 1L
    override val name: String = "Source"

    override suspend fun getPopularContent(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getLatestUpdates(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getSearchContent(
        page: Int,
        query: String,
        filters: EntryFilterList,
    ): EntryPageResult<SEntry> = error("Not used")

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh {
        if (fetchChapters) {
            chapterRequests++
            error("A merged entry has no chapters")
        }
        return EntryRefresh(if (fetchDetails) entry.copy().apply { merged = true } else entry, existingChapters)
    }

    override suspend fun getMergedEntries(entry: SEntry): List<SEntry> = listOf(
        SEntry.create().apply {
            url = "/member"
            title = "Member"
            type = EntryType.MANGA
        },
    )

    override suspend fun getMedia(chapter: SEntryChapter, selection: PlaybackSelection): EntryMedia = error("Not used")
}

// Like a source whose details page has no art and which passes the stored chapter list through
private class DetailsWithoutArtSource : UnifiedSource {
    override val id: Long = 1L
    override val name: String = "Source"

    override suspend fun getPopularContent(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getLatestUpdates(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getSearchContent(
        page: Int,
        query: String,
        filters: EntryFilterList,
    ): EntryPageResult<SEntry> = error("Not used")

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh {
        val details = SEntry.create().apply {
            url = entry.url
            title = entry.title
            description = "Updated"
            type = entry.type
        }
        return EntryRefresh(details, existingChapters)
    }

    override suspend fun getMedia(chapter: SEntryChapter, selection: PlaybackSelection): EntryMedia = error("Not used")
}

// Like Movy, whose details for a season's page are its series' details
private class SeriesTitledDetailsSource : UnifiedSource {
    override val id: Long = 1L
    override val name: String = "Source"

    override suspend fun getPopularContent(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getLatestUpdates(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getSearchContent(
        page: Int,
        query: String,
        filters: EntryFilterList,
    ): EntryPageResult<SEntry> = error("Not used")

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh = EntryRefresh(entry.copy().apply { title = "Series" }, existingChapters)

    override suspend fun getMedia(chapter: SEntryChapter, selection: PlaybackSelection): EntryMedia = error("Not used")
}

private class TestSource(
    private val chapters: List<SEntryChapter> = emptyList(),
    private val groups: List<SEntryChapterGroup> = emptyList(),
) : UnifiedSource {
    override val id: Long = 1L
    override val name: String = "Source"

    override suspend fun getPopularContent(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getLatestUpdates(page: Int): EntryPageResult<SEntry> = error("Not used")
    override suspend fun getSearchContent(
        page: Int,
        query: String,
        filters: EntryFilterList,
    ): EntryPageResult<SEntry> = error("Not used")

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh = EntryRefresh(entry, if (fetchChapters) chapters else existingChapters, groups)
    override suspend fun getMedia(chapter: SEntryChapter, selection: PlaybackSelection): EntryMedia = error("Not used")
}
