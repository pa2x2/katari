package eu.kanade.tachiyomi.source.adapter

import app.katari.core.common.chapter.chapterVolume
import app.katari.core.common.chapter.chapterVolumeKey
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.PreferenceScreen
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.asEntryImagePages
import eu.kanade.tachiyomi.source.entry.ChapterAccess
import eu.kanade.tachiyomi.source.entry.ChapterCounts
import eu.kanade.tachiyomi.source.entry.ChapterNumberRecognitionSource
import eu.kanade.tachiyomi.source.entry.ChapterWebViewSource
import eu.kanade.tachiyomi.source.entry.ConfigurableSource
import eu.kanade.tachiyomi.source.entry.EntryCatalogueSource
import eu.kanade.tachiyomi.source.entry.EntryCounts
import eu.kanade.tachiyomi.source.entry.EntryFact
import eu.kanade.tachiyomi.source.entry.EntryFilterList
import eu.kanade.tachiyomi.source.entry.EntryImagePage
import eu.kanade.tachiyomi.source.entry.EntryItemOrientation
import eu.kanade.tachiyomi.source.entry.EntryItemOrientationProvider
import eu.kanade.tachiyomi.source.entry.EntryLink
import eu.kanade.tachiyomi.source.entry.EntryMedia
import eu.kanade.tachiyomi.source.entry.EntryPageResult
import eu.kanade.tachiyomi.source.entry.EntryRating
import eu.kanade.tachiyomi.source.entry.EntryRefresh
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.source.entry.EntryUpdateStrategy
import eu.kanade.tachiyomi.source.entry.EntryUriType
import eu.kanade.tachiyomi.source.entry.PlaybackSelection
import eu.kanade.tachiyomi.source.entry.RelatedEntriesSource
import eu.kanade.tachiyomi.source.entry.RelatedEntryGroup
import eu.kanade.tachiyomi.source.entry.ResolvableSource
import eu.kanade.tachiyomi.source.entry.ResolvedUri
import eu.kanade.tachiyomi.source.entry.ResumableEntryImageSource
import eu.kanade.tachiyomi.source.entry.SEntry
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.SourceHomePage
import eu.kanade.tachiyomi.source.entry.SourceMetadata
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import eu.kanade.tachiyomi.source.entry.WebViewSource
import eu.kanade.tachiyomi.source.entryStatusOf
import eu.kanade.tachiyomi.source.failure.runExtensionCode
import eu.kanade.tachiyomi.source.mangaStatusOf
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.source.toEntryContentRating
import eu.kanade.tachiyomi.source.toEntryFilterList
import eu.kanade.tachiyomi.source.toEntryReadingMode
import eu.kanade.tachiyomi.source.toEntryUpdateStrategy
import eu.kanade.tachiyomi.source.toLegacyContentRating
import eu.kanade.tachiyomi.source.toLegacyPage
import eu.kanade.tachiyomi.source.toLegacyReadingMode
import eu.kanade.tachiyomi.source.toLegacyUpdateStrategy
import eu.kanade.tachiyomi.source.withLegacyFilterValues
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Headers
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import tachiyomi.domain.entry.model.volumeGroups
import kotlin.coroutines.Continuation
import kotlin.time.Instant
import eu.kanade.tachiyomi.source.ConfigurableSource as LegacyConfigurableSource
import eu.kanade.tachiyomi.source.UnmeteredSource as LegacyUnmeteredSource

val LEGACY_MANGA_SOURCE_SUPPORTED_ENTRY_TYPES: Set<EntryType> = setOf(EntryType.MANGA)

/**
 * Wraps a legacy manga [Source] as a [UnifiedSource].
 *
 * All returned items report [EntryType.MANGA]. Every [Source] can be browsed: since
 * tachiyomix 1.7 a source needs no [CatalogueSource] for it. [LegacyConfigurableSource]
 * is bridged so that extension preferences keep working. The settings screen reads preferences
 * through the host's [eu.kanade.tachiyomi.source.entry.EntryPreferenceProvider],
 * which resolves the same file the extension opens by its own `source_<id>`.
 *
 * Every wrapped source is a [ResolvableSource]; one whose extension opens no links recognises none.
 *
 * Calls that run the extension's code go through [runExtensionCode], so an extension whose
 * code can't link fails only those calls.
 */
open class LegacyMangaSourceAdapter(
    val source: Source,
) : EntryCatalogueSource,
    SourceMetadata,
    EntryItemOrientationProvider,
    ChapterNumberRecognitionSource,
    ResolvableSource {

    override val id: Long get() = source.id
    override val name: String get() = source.name

    // A source without CatalogueSource has only the language tag of tachiyomix 1.7
    override val lang: String get() = source.lang.ifEmpty { source.language }
    override val supportsLatest: Boolean get() = source.supportsLatest
    override val supportedEntryTypes: Set<EntryType> = LEGACY_MANGA_SOURCE_SUPPORTED_ENTRY_TYPES
    override val itemOrientation: EntryItemOrientation = EntryItemOrientation.VERTICAL

    private val filterRequests = Mutex()

    override fun getFilterList(): EntryFilterList = runExtensionCode { source.getFilterList().toEntryFilterList() }

    override suspend fun getPopularContent(page: Int): EntryPageResult<SEntry> =
        runExtensionCode { source.getPopularManga(page).toEntryPageResult() }

    override suspend fun getLatestUpdates(page: Int): EntryPageResult<SEntry> =
        runExtensionCode { source.getLatestUpdates(page).toEntryPageResult() }

    override suspend fun getSearchContent(
        page: Int,
        query: String,
        filters: EntryFilterList,
    ): EntryPageResult<SEntry> =
        filterRequests.withLock {
            filters.withLegacyFilterValues {
                runExtensionCode { source.getSearchManga(page, query, it).toEntryPageResult() }
            }
        }

    override suspend fun refresh(
        entry: SEntry,
        existingChapters: List<SEntryChapter>,
        fetchDetails: Boolean,
        fetchChapters: Boolean,
    ): EntryRefresh {
        require(entry.type == EntryType.MANGA) {
            "Legacy manga source only supports manga entries"
        }
        // Sources built on Keiyoushi's library reject a call that asks for nothing
        if (!fetchDetails && !fetchChapters) return EntryRefresh(entry = entry, chapters = existingChapters)
        val manga = entry.toSManga()
        return runExtensionCode {
            val update = source.getMangaUpdate(
                manga = manga,
                chapters = existingChapters.map { it.toSChapter() },
                fetchDetails = fetchDetails,
                fetchChapters = fetchChapters,
            )
            // Since tachiyomix 1.7 each part is a request the source makes only when it is read
            coroutineScope {
                val chapters = if (fetchChapters) {
                    async {
                        update.chapters().map { chapter ->
                            if (source is HttpSource) {
                                @Suppress("DEPRECATION")
                                source.prepareNewChapter(chapter, manga)
                            }
                            chapter.toSEntryChapter()
                        }
                    }
                } else {
                    null
                }
                val refreshedEntry = if (fetchDetails) update.manga().toSEntry(fallback = entry) else entry
                val refreshedChapters = chapters?.await() ?: existingChapters
                EntryRefresh(
                    entry = refreshedEntry,
                    chapters = refreshedChapters,
                    chapterGroups = refreshedChapters.volumeGroups(),
                )
            }
        }
    }

    override suspend fun getMedia(
        chapter: SEntryChapter,
        selection: PlaybackSelection,
    ): EntryMedia {
        return EntryMedia.ImagePages(
            pages = runExtensionCode { source.getPageList(chapter.toSChapter()) }.asEntryImagePages(),
        )
    }

    override fun getUriType(uri: String): EntryUriType = runExtensionCode { source.entryUriType(uri) }

    override suspend fun getEntry(uri: String): SEntry? = resolveUri(uri)?.entry

    override suspend fun getChapter(uri: String): SEntryChapter? = resolveUri(uri)?.chapter

    override suspend fun resolveUri(uri: String): ResolvedUri? = runExtensionCode { source.resolveEntryUri(uri) }
}

private interface LegacyRelatedEntriesBridge : RelatedEntriesSource {

    val source: Source

    override suspend fun getRelatedEntries(entry: SEntry): List<RelatedEntryGroup> {
        require(entry.type == EntryType.MANGA) {
            "Legacy manga source only supports manga entries"
        }
        val manga = entry.toSManga()
        val entries = runExtensionCode { source.relatedManga(manga) }.map { it.toSEntry(fallback = null) }
        return listOf(RelatedEntryGroup(title = null, entries = entries))
    }
}

internal open class LegacyMangaRelatedSourceAdapter(
    source: Source,
) : LegacyMangaSourceAdapter(source), LegacyRelatedEntriesBridge

/**
 * Wraps a legacy manga [HttpSource] and exposes Entry-era browser capabilities.
 */
open class LegacyMangaWebViewSourceAdapter(
    source: HttpSource,
) : LegacyMangaSourceAdapter(source), ResumableEntryImageSource, ChapterWebViewSource, SourceHomePage {

    private val httpSource: HttpSource get() = source as HttpSource

    override val client: OkHttpClient get() = runExtensionCode { httpSource.client }
    override val headers: Headers get() = runExtensionCode { httpSource.headers }

    override fun getContentUrl(entry: SEntry): String =
        runExtensionCode { httpSource.getMangaUrl(entry.toSManga()) }

    override fun getChapterUrl(chapter: SEntryChapter): String =
        runExtensionCode { httpSource.getChapterUrl(chapter.toSChapter()) }

    override fun getWebViewHeaders(): Map<String, String> =
        headers.toMultimap().mapValues { it.value.getOrNull(0) ?: "" }

    override fun getHomeUrl(): String? =
        runExtensionCode { httpSource.getHomeUrl() }

    override suspend fun getImageUrl(page: EntryImagePage): String =
        page.imageUrl ?: runExtensionCode { httpSource.getImageUrl(page.toLegacyPage()) }

    override fun imageRequest(page: EntryImagePage, imageUrl: String): Request =
        GET(imageUrl, headers)

    override suspend fun getImage(page: EntryImagePage, progress: ProgressListener?): Response =
        runExtensionCode { httpSource.getImage(page.toLegacyPage(progress)) }

    override suspend fun getImage(
        page: EntryImagePage,
        progress: ProgressListener?,
        existingSize: Long,
    ): Response = runExtensionCode { httpSource.getImage(page.toLegacyPage(progress), existingSize) }

    override suspend fun getMusic(page: EntryImagePage): Response =
        runExtensionCode { httpSource.getMusic(page.toLegacyPage()) }
}

internal open class LegacyMangaRelatedWebViewSourceAdapter(
    source: HttpSource,
) : LegacyMangaWebViewSourceAdapter(source), LegacyRelatedEntriesBridge

/**
 * Wraps a legacy manga [LegacyConfigurableSource] as a unified [ConfigurableSource].
 */
open class LegacyMangaConfigurableSourceAdapter(
    source: Source,
) : LegacyMangaSourceAdapter(source), ConfigurableSource {

    private val configurableSource: LegacyConfigurableSource
        get() = source as LegacyConfigurableSource

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        runExtensionCode { configurableSource.setupPreferenceScreen(screen) }
    }
}

internal open class LegacyMangaRelatedConfigurableSourceAdapter(
    source: Source,
) : LegacyMangaConfigurableSourceAdapter(source), LegacyRelatedEntriesBridge

/**
 * Wraps a legacy manga [HttpSource] that also has source preferences.
 */
open class LegacyMangaWebViewConfigurableSourceAdapter(
    source: HttpSource,
) : LegacyMangaConfigurableSourceAdapter(
    source,
),
    ResumableEntryImageSource,
    ChapterWebViewSource,
    SourceHomePage {

    private val httpSource: HttpSource get() = source as HttpSource

    override val client: OkHttpClient get() = runExtensionCode { httpSource.client }
    override val headers: Headers get() = runExtensionCode { httpSource.headers }

    override fun getContentUrl(entry: SEntry): String =
        runExtensionCode { httpSource.getMangaUrl(entry.toSManga()) }

    override fun getChapterUrl(chapter: SEntryChapter): String =
        runExtensionCode { httpSource.getChapterUrl(chapter.toSChapter()) }

    override fun getWebViewHeaders(): Map<String, String> =
        headers.toMultimap().mapValues { it.value.getOrNull(0) ?: "" }

    override fun getHomeUrl(): String? =
        runExtensionCode { httpSource.getHomeUrl() }

    override suspend fun getImageUrl(page: EntryImagePage): String =
        page.imageUrl ?: runExtensionCode { httpSource.getImageUrl(page.toLegacyPage()) }

    override fun imageRequest(page: EntryImagePage, imageUrl: String): Request =
        GET(imageUrl, headers)

    override suspend fun getImage(page: EntryImagePage, progress: ProgressListener?): Response =
        runExtensionCode { httpSource.getImage(page.toLegacyPage(progress)) }

    override suspend fun getImage(
        page: EntryImagePage,
        progress: ProgressListener?,
        existingSize: Long,
    ): Response = runExtensionCode { httpSource.getImage(page.toLegacyPage(progress), existingSize) }

    override suspend fun getMusic(page: EntryImagePage): Response =
        runExtensionCode { httpSource.getMusic(page.toLegacyPage()) }
}

internal open class LegacyMangaRelatedWebViewConfigurableSourceAdapter(
    source: HttpSource,
) : LegacyMangaWebViewConfigurableSourceAdapter(source), LegacyRelatedEntriesBridge

/**
 * Adapts a legacy manga [Source] to the unified source contract.
 *
 * The returned instance implements [ConfigurableSource], [WebViewSource], [RelatedEntriesSource] and
 * [eu.kanade.tachiyomi.source.entry.UnmeteredSource] when the legacy source has those capabilities.
 *
 * @param relatesInUpdates whether the source was built when its updates could already bring related manga; see
 * [relatedManga].
 */
fun Source.asUnifiedSource(relatesInUpdates: Boolean = false): UnifiedSource {
    val unmetered = this is LegacyUnmeteredSource
    val related = canRelateManga(relatesInUpdates)
    return when {
        this is HttpSource && this is LegacyConfigurableSource && related ->
            if (unmetered) {
                LegacyMangaUnmeteredRelatedWebViewConfigurableSourceAdapter(this)
            } else {
                LegacyMangaRelatedWebViewConfigurableSourceAdapter(this)
            }
        this is HttpSource && this is LegacyConfigurableSource ->
            if (unmetered) {
                LegacyMangaUnmeteredWebViewConfigurableSourceAdapter(this)
            } else {
                LegacyMangaWebViewConfigurableSourceAdapter(this)
            }
        this is HttpSource && related ->
            if (unmetered) {
                LegacyMangaUnmeteredRelatedWebViewSourceAdapter(this)
            } else {
                LegacyMangaRelatedWebViewSourceAdapter(this)
            }
        this is HttpSource ->
            if (unmetered) {
                LegacyMangaUnmeteredWebViewSourceAdapter(this)
            } else {
                LegacyMangaWebViewSourceAdapter(this)
            }
        this is LegacyConfigurableSource && related ->
            if (unmetered) {
                LegacyMangaUnmeteredRelatedConfigurableSourceAdapter(this)
            } else {
                LegacyMangaRelatedConfigurableSourceAdapter(this)
            }
        this is LegacyConfigurableSource ->
            if (unmetered) {
                LegacyMangaUnmeteredConfigurableSourceAdapter(this)
            } else {
                LegacyMangaConfigurableSourceAdapter(this)
            }
        related ->
            if (unmetered) LegacyMangaUnmeteredRelatedSourceAdapter(this) else LegacyMangaRelatedSourceAdapter(this)
        unmetered -> LegacyMangaUnmeteredSourceAdapter(this)
        else -> LegacyMangaSourceAdapter(this)
    }
}

/**
 * Whether the source may have related manga. Keiyoushi's sources answer for themselves; one that only can since
 * tachiyomix 1.7 tells with each update, so it has to be asked to find out.
 */
private fun Source.canRelateManga(relatesInUpdates: Boolean): Boolean = when {
    this !is CatalogueSource -> relatesInUpdates
    disableRelatedMangas -> false
    implementsRelatedManga() -> supportsRelatedMangas
    else -> relatesInUpdates
}

/**
 * Manga related to [manga], from Keiyoushi's own call where the source has it, and otherwise from an update, whose
 * details are asked for only because it has to ask for something: a source that defers them never requests them.
 */
private suspend fun Source.relatedManga(manga: SManga): List<SManga> {
    if (this is CatalogueSource && implementsRelatedManga()) return fetchRelatedMangaList(manga)
    val update = getMangaUpdate(manga, chapters = emptyList(), fetchDetails = true, fetchChapters = false)
    return update.related?.invoke().orEmpty()
}

private fun CatalogueSource.implementsRelatedManga(): Boolean =
    generateSequence(javaClass as Class<*>?) { it.superclass }
        .takeWhile { it != HttpSource::class.java && it != Any::class.java }
        .any { type ->
            type.declaredMethods.any { method ->
                method.name == "fetchRelatedMangaList" &&
                    method.parameterTypes.size == 2 &&
                    method.parameterTypes[0] == SManga::class.java &&
                    method.parameterTypes[1] == Continuation::class.java
            }
        }

private fun MangasPage.toEntryPageResult(): EntryPageResult<SEntry> =
    EntryPageResult(mangas.map { it.toSEntry(fallback = null) }, hasNextPage)

internal fun SManga.toSEntry(fallback: SEntry?): SEntry = SEntry.create().also {
    val fallbackUrl = fallback?.let { readInitialized { it.url } }
    val fallbackTitle = fallback?.let { readInitialized { it.title } }
    val resolvedUrl = readInitialized { url } ?: fallbackUrl.orEmpty()
    it.url = resolvedUrl
    it.title = readInitialized { title } ?: fallbackTitle ?: resolvedUrl
    it.alternativeTitles = altTitles
    it.language = language
    it.originalLanguage = originalLanguage
    it.artist = artist
    it.author = author
    it.description = description
    it.genre = genres.ifEmpty { null }
    it.status = entryStatusOf(status)
    it.thumbnailUrl = thumbnail_url
    it.backgroundUrl = banner
    it.contentRating = contentRating?.toEntryContentRating()
    it.readingMode = readingMode?.toEntryReadingMode()
    it.rating = rating?.let { rating -> EntryRating(rating.score, rating.votes) }
    it.counts = stats.let { stats -> EntryCounts(stats.views, stats.likes, stats.followers) }
    it.facts = extraInfo.map { info -> EntryFact(info.label, info.value) }
    it.links = externalLinks.map { link -> EntryLink(link.label, link.url, link.language) }
    it.updateStrategy = update_strategy.toEntryUpdateStrategy()
    it.initialized = initialized
    it.memo = memo
    it.type = EntryType.MANGA
}

private inline fun <T> readInitialized(block: () -> T): T? {
    return try {
        block()
    } catch (_: UninitializedPropertyAccessException) {
        null
    }
}

internal fun SEntry.toSManga(): SManga = SManga.create().also {
    it.url = url
    it.title = title
    it.altTitles = alternativeTitles
    it.language = language
    it.originalLanguage = originalLanguage
    it.artist = artist
    it.author = author
    it.description = description
    it.genres = genre.orEmpty()
    it.status = mangaStatusOf(status)
    it.thumbnail_url = thumbnailUrl
    it.banner = backgroundUrl
    it.contentRating = contentRating?.toLegacyContentRating()
    it.readingMode = readingMode?.toLegacyReadingMode()
    it.rating = rating?.let { rating -> SManga.Rating(rating.score, rating.votes) }
    it.stats = counts.let { counts -> SManga.Stats(counts.views, counts.likes, counts.followers) }
    it.extraInfo = facts.map { fact -> SManga.ExtraInfo(fact.label, fact.value) }
    it.externalLinks = links.map { link -> SManga.ExternalLink(link.label, link.url, link.language) }
    it.update_strategy = updateStrategy?.toLegacyUpdateStrategy() ?: UpdateStrategy.ALWAYS_UPDATE
    it.initialized = initialized
    it.memo = memo
}

internal fun SChapter.toSEntryChapter(): SEntryChapter = SEntryChapter.create().also {
    it.url = url
    it.name = name
    it.dateUpload = date_upload
    it.number = number
    it.group = chapterVolumeKey(volume)
    it.scanlators = scanlators
    it.language = language
    it.previewUrl = thumbnail?.url
    // 1:1 is also what a tachiyomix extension leaves when it doesn't know the shape, and none sends it on purpose
    it.previewAspectRatio = thumbnail?.aspectRatio?.takeIf { ratio -> ratio != 1.0 }?.toFloat()
    it.hasMusic = hasMusic
    it.access = contentAccess.toChapterAccess()
    it.note = note
    it.counts = stats.let { stats -> ChapterCounts(stats.views, stats.likes) }
    it.memo = memo
}

private fun SEntryChapter.toSChapter(): SChapter = SChapter.create().also {
    it.url = url
    it.name = name
    it.date_upload = dateUpload
    it.number = number
    it.volume = chapterVolume(group)
    it.scanlators = scanlators
    it.language = language
    it.thumbnail = previewUrl?.let { url -> SChapter.Thumbnail(url, previewAspectRatio?.toDouble() ?: 1.0) }
    it.hasMusic = hasMusic
    it.contentAccess = access.toContentAccess()
    it.note = note
    it.stats = counts.let { counts -> SChapter.Stats(counts.views, counts.likes) }
    it.memo = memo
}

private fun SChapter.ContentAccess.toChapterAccess(): ChapterAccess = when (this) {
    SChapter.ContentAccess.Open -> ChapterAccess.Open
    SChapter.ContentAccess.Unlocked -> ChapterAccess.Unlocked
    SChapter.ContentAccess.Locked -> ChapterAccess.Locked
    is SChapter.ContentAccess.Scheduled -> ChapterAccess.Scheduled(unlockAt.toEpochMilliseconds())
}

private fun ChapterAccess.toContentAccess(): SChapter.ContentAccess = when (this) {
    ChapterAccess.Open -> SChapter.ContentAccess.Open
    ChapterAccess.Unlocked -> SChapter.ContentAccess.Unlocked
    ChapterAccess.Locked -> SChapter.ContentAccess.Locked
    is ChapterAccess.Scheduled -> SChapter.ContentAccess.Scheduled(Instant.fromEpochMilliseconds(unlockAt))
}
