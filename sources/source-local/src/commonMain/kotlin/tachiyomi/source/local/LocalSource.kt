package tachiyomi.source.local

import app.katari.core.archive.ArchiveOpener
import app.katari.core.pdf.PdfOpener
import app.katari.localtitle.chapter.ChapterInside
import dev.icerock.moko.resources.StringResource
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
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.i18n.*
import tachiyomi.source.local.book.LocalBookOpener
import tachiyomi.source.local.comic.ComicInfoReader
import tachiyomi.source.local.comic.LocalComicOpener
import tachiyomi.source.local.details.LocalTitleDetailsReader
import tachiyomi.source.local.filter.OrderBy
import tachiyomi.source.local.filter.TypeFilter
import tachiyomi.source.local.image.LocalChapterCovers
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.Format
import tachiyomi.source.local.io.LocalSourceFileSystem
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
 * its chapters, which the type's [LocalTitles] reads. [localize] gives the text of the source's name, filters and errors,
 * and [typeName] what each type is called.
 */
class LocalSource(
    private val fileSystem: LocalSourceFileSystem,
    coverManager: LocalCoverManager,
    chapterCovers: LocalChapterCovers,
    archives: ArchiveOpener,
    pdfs: PdfOpener,
    detailsReader: LocalTitleDetailsReader,
    xml: XML,
    private val localize: (StringResource) -> String,
    private val typeName: (EntryType) -> StringResource,
) : EntryCatalogueSource,
    EmptyChapterListSource,
    SourceMetadata,
    UnmeteredSource,
    LocalTitleFolders {

    private val comicInfoReader = ComicInfoReader(xml)

    private val comics = LocalComics(
        fileSystem,
        coverManager,
        detailsReader,
        localize,
        chapterCovers,
        LocalComicOpener(archives, comicInfoReader),
        comicInfoReader,
    )

    // Comics last: they take any chapter address no other type knows as its own
    private val titles: Map<EntryType, LocalTitles> = listOf(
        LocalAnime(fileSystem, coverManager, detailsReader, localize),
        LocalBooks(fileSystem, coverManager, detailsReader, localize, chapterCovers, LocalBookOpener(archives, pdfs)),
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
        val directories = titles.values
            .filter { type == null || it.type == type }
            .flatMap { titlesOfType ->
                fileSystem.getContents(titlesOfType.type).titleDirectories.map { TitleDirectory(titlesOfType, it) }
            }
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
            compareBy(TitleDirectory::lastModified)
        } else {
            compareBy(String.CASE_INSENSITIVE_ORDER, TitleDirectory::name)
        }

        val entries = directories
            .sortedWith(if (order.ascending) byChoice else byChoice.reversed())
            .map { directory ->
                async { directory.titles.getListed(directory.name).toSEntry() }
            }
            .awaitAll()

        EntryPageResult(entries, false)
    }

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh {
        val titlesOfType = titles.getValue(entry.type)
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
        titles.values.firstNotNullOf { it.getMedia(chapter.url) }
    }

    override suspend fun readFolder(type: EntryType, url: String): LocalTitleFolder? =
        titles.getValue(type).readFolder(url)

    override suspend fun readTitleInside(type: EntryType, url: String): LocalTitleInside? =
        titles.getValue(type).readTitleInside(url)

    override suspend fun readChapterInside(type: EntryType, file: StorageFile): ChapterInside? =
        titles.getValue(type).readChapterInside(file)

    /** The file the comic chapter at [chapterUrl] is read from. */
    fun getFormat(chapterUrl: String): Format = comics.getFormat(chapterUrl)

    override fun getFilterList() = EntryFilterList(TypeFilter(localize, typeName), OrderBy.title(localize))

    private class TitleDirectory(val titles: LocalTitles, directory: StorageFile) {
        val name = directory.name.orEmpty()
        val lastModified by lazy(LazyThreadSafetyMode.NONE) { titles.lastModified(directory) }
    }

    companion object {
        const val ID = LOCAL_SOURCE_ID

        private val LATEST_THRESHOLD = 7.days.inWholeMilliseconds
    }
}

fun Entry.isLocal(): Boolean = source == LocalSource.ID

fun DomainSource.isLocal(): Boolean = id == LocalSource.ID
