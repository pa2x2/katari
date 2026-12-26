package tachiyomi.source.local

import app.katari.core.archive.ArchiveOpener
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
import kotlinx.serialization.json.Json
import nl.adaptivity.xmlutil.serialization.XML
import tachiyomi.core.common.storage.StorageFile
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.identity.LOCAL_SOURCE_ID
import tachiyomi.i18n.*
import tachiyomi.source.local.filter.OrderBy
import tachiyomi.source.local.filter.TypeFilter
import tachiyomi.source.local.image.LocalCoverManager
import tachiyomi.source.local.io.Format
import tachiyomi.source.local.io.LocalSourceFileSystem
import tachiyomi.source.local.title.LocalComics
import tachiyomi.source.local.title.LocalFileTitles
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
    private val coverManager: LocalCoverManager,
    archives: ArchiveOpener,
    json: Json,
    xml: XML,
    private val localize: (StringResource) -> String,
    private val typeName: (EntryType) -> StringResource,
) : EntryCatalogueSource, EmptyChapterListSource, SourceMetadata, UnmeteredSource {

    private val comics = LocalComics(fileSystem, coverManager, archives, json, xml, localize)

    private val titles: Map<EntryType, LocalTitles> = listOf(
        comics,
        LocalFileTitles(EntryType.ANIME, fileSystem, coverManager),
        LocalFileTitles(EntryType.BOOK, fileSystem, coverManager),
    ).associateBy(LocalTitles::type)

    @Suppress("PrivatePropertyName")
    private val PopularFilters = EntryFilterList(OrderBy.Popular(localize))

    @Suppress("PrivatePropertyName")
    private val LatestFilters = EntryFilterList(OrderBy.Latest(localize))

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
        var directories = titles.values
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

        filters.forEach { filter ->
            when (filter) {
                is OrderBy.Popular -> {
                    directories = if (filter.state!!.ascending) {
                        directories.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, TitleDirectory::name))
                    } else {
                        directories.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER, TitleDirectory::name))
                    }
                }
                is OrderBy.Latest -> {
                    directories = if (filter.state!!.ascending) {
                        directories.sortedBy(TitleDirectory::lastModified)
                    } else {
                        directories.sortedByDescending(TitleDirectory::lastModified)
                    }
                }
                else -> {
                    /* Do nothing */
                }
            }
        }

        val entries = directories
            .map { directory ->
                async {
                    LocalEntryMetadata(
                        type = directory.titles.type,
                        title = directory.name,
                        url = directory.name,
                        thumbnailUrl = coverManager.find(directory.titles.type, directory.name)?.uri,
                    ).toSEntry()
                }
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
        EntryMedia.ImagePages(comics.getImagePages(chapter.url))
    }

    /** The file the comic chapter at [chapterUrl] is read from. */
    fun getFormat(chapterUrl: String): Format = comics.getFormat(chapterUrl)

    override fun getFilterList() = EntryFilterList(TypeFilter(localize, typeName), OrderBy.Popular(localize))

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
