package tachiyomi.source.local

import app.katari.core.archive.ArchiveOpener
import app.katari.core.pdf.PdfOpener
import app.katari.localtitle.LocalTitleKey
import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.chapter.chapterPlace
import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.source.entry.ArtworkSource
import eu.kanade.tachiyomi.source.entry.EmptyChapterListSource
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryPageResult
import eu.kanade.tachiyomi.source.entry.EntryRefresh
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SourceMetadata
import eu.kanade.tachiyomi.source.entry.UnmeteredSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import okhttp3.Headers
import okhttp3.OkHttpClient
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.i18n.*
import tachiyomi.source.local.book.LocalBookOpener
import tachiyomi.source.local.comic.LocalComicOpener
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.download.LocalChapterFiles
import tachiyomi.source.local.download.MissingChapterFiles
import tachiyomi.source.local.download.TitleFilesByChapter
import tachiyomi.source.local.filter.OrderBy
import tachiyomi.source.local.filter.TypeFilter
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.Format
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.server.FilePlace
import tachiyomi.source.local.server.ListedServerTitle
import tachiyomi.source.local.server.LocalTitlePlaces
import tachiyomi.source.local.server.ServerTitleFile
import tachiyomi.source.local.server.ServerTitles
import tachiyomi.source.local.title.LocalAnime
import tachiyomi.source.local.title.LocalBooks
import tachiyomi.source.local.title.LocalComics
import tachiyomi.source.local.title.LocalTitleFolder
import tachiyomi.source.local.title.LocalTitleFolders
import tachiyomi.source.local.title.LocalTitleInside
import tachiyomi.source.local.title.LocalTitles
import kotlin.time.Duration.Companion.days
import tachiyomi.domain.source.model.Source as DomainSource

/**
 * The person's own titles in the storage location: a folder for each type, in it a folder for each title, and in that
 * its chapters, which the type's [LocalTitles] reads. Those their other devices keep on the sync server are listed with
 * them. [localize] gives the text of the source's name, filters and errors,
 * and [typeName] what each type is called.
 */
class LocalSource(
    private val fileSystem: LocalSourceFileSystem,
    private val server: ServerTitles,
    private val places: LocalTitlePlaces,
    coverManager: LocalCoverManager,
    chapterCovers: LocalChapterCovers,
    archives: ArchiveOpener,
    pdfs: PdfOpener,
    detailsReader: LocalTitleDetailsReader,
    private val localize: (StringResource) -> String,
    private val typeName: (EntryType) -> StringResource,
) : EntryCatalogueSource,
    EmptyChapterListSource,
    SourceMetadata,
    UnmeteredSource,
    ArtworkSource,
    LocalTitleFolders,
    LocalChapterFiles {

    private val comics = LocalComics(
        fileSystem,
        server,
        coverManager,
        detailsReader,
        localize,
        chapterCovers,
        LocalComicOpener(archives),
    )

    // Comics last: they take any chapter address no other type knows as its own
    private val titles: Map<EntryType, LocalTitles> = listOf(
        LocalAnime(fileSystem, server, coverManager, detailsReader, localize),
        LocalBooks(
            fileSystem,
            server,
            coverManager,
            detailsReader,
            localize,
            chapterCovers,
            LocalBookOpener(archives, pdfs),
        ),
        comics,
    ).associateBy(LocalTitles::type)

    @Suppress("PrivatePropertyName")
    private val PopularFilters = EntryFilterList(OrderBy.title(localize))

    @Suppress("PrivatePropertyName")
    private val LatestFilters = EntryFilterList(OrderBy.newest(localize))

    override val name: String = localize(MR.strings.local_source)

    override val id: Long = ID

    override val lang: String = "other"

    override val supportedEntryTypes: Set<EntryType> = titles.keys

    override fun toString() = name

    override val supportsLatest: Boolean = true

    // Only the pictures on the server come over it: those here have addresses of their own
    override val client: OkHttpClient get() = server.client

    override val headers: Headers = Headers.EMPTY

    // Browse related
    override suspend fun getPopularContent(page: Int) = getSearchContent(page, "", PopularFilters)

    override suspend fun getLatestUpdates(page: Int) = getSearchContent(page, "", LatestFilters)

    override suspend fun getSearchContent(
        page: Int,
        query: String,
        filters: EntryFilterList,
    ): EntryPageResult<SEntry> = withIOContext {
        val lastModifiedLimit = if (filters === LatestFilters) {
            System.currentTimeMillis() - LATEST_THRESHOLD
        } else {
            0L
        }

        val type = filters.firstNotNullOfOrNull { (it as? TypeFilter)?.type }
        val onServer = server.list().associateBy { it.key }
        val listed = titles.values
            .filter { type == null || it.type == type }
            .flatMap { listTitles(it, onServer) }
            .filter {
                if (lastModifiedLimit == 0L && query.isBlank()) {
                    true
                } else if (lastModifiedLimit == 0L) {
                    it.name.contains(query, ignoreCase = true)
                } else {
                    it.lastModified >= lastModifiedLimit
                }
            }

        val order = filters.firstNotNullOfOrNull { it as? OrderBy } ?: OrderBy.title(localize)
        val byChoice = if (order.byDate) {
            compareBy(ListedTitle::lastModified)
        } else {
            compareBy(String.CASE_INSENSITIVE_ORDER, ListedTitle::name)
        }

        val entries = listed
            .sortedWith(if (order.ascending) byChoice else byChoice.reversed())
            .map { title ->
                async { title.titles.getListed(title.name).toSEntry() }
            }
            .awaitAll()

        EntryPageResult(entries, false)
    }

    private fun listTitles(
        titlesOfType: LocalTitles,
        onServer: Map<LocalTitleKey, ListedServerTitle>,
    ): List<ListedTitle> {
        val here = fileSystem.getContents(titlesOfType.type).titleDirectories
            .associate { it.name.orEmpty() to it.file }
        val there = onServer.keys.filter { it.type == titlesOfType.type }.map { it.folder }
        return (here.keys + there).map { name ->
            val key = LocalTitleKey(titlesOfType.type, name)
            ListedTitle(titlesOfType, name, here[name], heardAt = onServer[key]?.let(::heardOfAt) ?: 0L)
        }
    }

    /** When this device last heard of something in [title] that it didn't have itself. */
    private fun heardOfAt(title: ListedServerTitle): Long {
        val place = places.titles[title.key]
        return title.files.filter { place?.of(it.path) !is FilePlace.Own }.maxOfOrNull { it.heardAt } ?: 0L
    }

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh {
        val titlesOfType = titles.getValue(entry.type)
        val title = LocalTitleKey(entry.type, entry.url)
        places.lookAgain(title)
        server.lookAgain(title)
        val details = if (fetchDetails) titlesOfType.getDetails(entry.toLocalEntryMetadata()).toSEntry() else null
        val list = if (fetchChapters) titlesOfType.getChapters(entry.toLocalEntryMetadata()) else null
        return EntryRefresh(
            entry = details ?: entry,
            chapters = list?.chapters ?: existingChapters,
            chapterGroups = list?.groups.orEmpty(),
        )
    }

    override suspend fun getMedia(
        chapter: SEntryChapter,
        selection: PlaybackSelection,
    ): EntryMedia = withIOContext {
        tellingAway(chapter.url) { titles.values.firstNotNullOf { it.getMedia(chapter.url) } }
    }

    override suspend fun readFolder(type: EntryType, url: String): LocalTitleFolder? =
        titles.getValue(type).readFolder(url)

    override suspend fun readTitleInside(type: EntryType, url: String): LocalTitleInside? =
        titles.getValue(type).readTitleInside(url)

    override suspend fun readChapterInside(type: EntryType, file: StorageFile): ChapterInside? =
        titles.getValue(type).readChapterInside(file)

    override suspend fun isMissing(type: EntryType, chapterUrl: String): Boolean {
        val place = chapterPlace(type, chapterUrl) ?: return false
        return titles.getValue(type).isMissing(place)
    }

    override suspend fun missingFiles(type: EntryType, chapterUrl: String): MissingChapterFiles? {
        val place = chapterPlace(type, chapterUrl) ?: return null
        return filesByChapter(LocalTitleKey(type, place.titleFolder))?.missingOf(place.path)
    }

    override suspend fun missingBesideChapters(title: LocalTitleKey): List<ServerTitleFile> {
        val place = places.titles[title] ?: return emptyList()
        return filesByChapter(title)?.missingBesideChapters(place::isHere).orEmpty()
    }

    override suspend fun missingOutsideChapters(title: LocalTitleKey): List<ServerTitleFile> {
        val place = places.titles[title] ?: return emptyList()
        return filesByChapter(title)?.missingOutsideChapters(place::isHere).orEmpty()
    }

    override suspend fun isShown(title: LocalTitleKey, path: String): Boolean =
        titles.getValue(title.type).isShown(title.folder, path)

    override suspend fun filesLeavingWith(title: LocalTitleKey, chapterUrls: Collection<String>): Set<String> {
        val place = places.titles[title] ?: return emptySet()
        val chapters = chapterUrls.mapNotNullTo(HashSet()) { chapterPlace(title.type, it)?.path }
        return filesByChapter(title)?.leavingWith(chapters, place::isHere).orEmpty()
    }

    private suspend fun filesByChapter(title: LocalTitleKey): TitleFilesByChapter? =
        titles.getValue(title.type).filesByChapter(title.folder)

    /** The file the comic chapter at [chapterUrl] is read from. */
    fun getFormat(chapterUrl: String): Format = tellingAway(chapterUrl) { comics.getFormat(chapterUrl) }

    /** Says that a chapter is only on the server where [read] couldn't find its file here. */
    private inline fun <T> tellingAway(chapterUrl: String, read: () -> T): T = try {
        read()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        if (titles.keys.none { places.chapter(it, chapterUrl) is FilePlace.OnServer }) throw e
        throw Exception(localize(MR.strings.local_file_not_here), e)
    }

    override fun getFilterList() = EntryFilterList(
        listOfNotNull(
            TypeFilter(localize, typeName),
            OrderBy.title(localize),
        ),
    )

    private class ListedTitle(
        val titles: LocalTitles,
        val name: String,
        private val directory: StorageFile?,
        private val heardAt: Long,
    ) {
        val lastModified by lazy(LazyThreadSafetyMode.NONE) {
            maxOf(directory?.let(titles::lastModified) ?: 0L, heardAt)
        }
    }

    companion object {
        const val ID = LOCAL_SOURCE_ID

        private val LATEST_THRESHOLD = 7.days.inWholeMilliseconds
    }
}

fun Entry.isLocal(): Boolean = source == LocalSource.ID

fun DomainSource.isLocal(): Boolean = id == LocalSource.ID
