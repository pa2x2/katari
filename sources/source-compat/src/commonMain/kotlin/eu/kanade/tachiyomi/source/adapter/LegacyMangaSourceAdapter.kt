package eu.kanade.tachiyomi.source.adapter

import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.ProgressListener
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.PreferenceScreen
import eu.kanade.tachiyomi.source.Source
import eu.kanade.tachiyomi.source.asEntryImagePage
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
import eu.kanade.tachiyomi.source.failure.runExtensionCode
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.model.UpdateStrategy
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.source.toEntryFilterList
import eu.kanade.tachiyomi.source.toEntryUpdateStrategy
import eu.kanade.tachiyomi.source.toLegacyPage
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
import tachiyomi.domain.entry.model.chapterVolume
import tachiyomi.domain.entry.model.chapterVolumeKey
import tachiyomi.domain.entry.model.volumeGroups
import kotlin.coroutines.Continuation
import kotlin.time.Instant
import eu.kanade.tachiyomi.source.ConfigurableSource as LegacyConfigurableSource
import eu.kanade.tachiyomi.source.UnmeteredSource as LegacyUnmeteredSource

val LEGACY_MANGA_SOURCE_SUPPORTED_ENTRY_TYPES: Set<EntryType> = setOf(EntryType.MANGA)

/**
 * Wraps a legacy manga [Source] as a [UnifiedSource].
 *
 * All returned items report [EntryType.MANGA]. [CatalogueSource] and
 * [LegacyConfigurableSource] capabilities are bridged so that catalogue browsing
 * and extension preferences keep working. The settings screen reads preferences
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
) : UnifiedSource,
    SourceMetadata,
    EntryItemOrientationProvider,
    ChapterNumberRecognitionSource,
    ResolvableSource {

    override val id: Long get() = source.id
    override val name: String get() = source.name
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
            pages = runExtensionCode { source.getPageList(chapter.toSChapter()) }.map { it.asEntryImagePage() },
        )
    }

    override fun getUriType(uri: String): EntryUriType = runExtensionCode { source.entryUriType(uri) }

    override suspend fun getEntry(uri: String): SEntry? = resolveUri(uri)?.entry

    override suspend fun getChapter(uri: String): SEntryChapter? = resolveUri(uri)?.chapter

    override suspend fun resolveUri(uri: String): ResolvedUri? = runExtensionCode { source.resolveEntryUri(uri) }
}

/**
 * Wraps a legacy manga [CatalogueSource] as an [EntryCatalogueSource].
 */
open class LegacyMangaCatalogueSourceAdapter(
    source: CatalogueSource,
) : LegacyMangaSourceAdapter(source), EntryCatalogueSource {

    private val catalogueSource: CatalogueSource get() = source as CatalogueSource

    override val lang: String get() = catalogueSource.lang
    override val supportsLatest: Boolean get() = catalogueSource.supportsLatest
}

private interface LegacyRelatedEntriesBridge : RelatedEntriesSource {

    val legacyRelatedSource: CatalogueSource

    override suspend fun getRelatedEntries(entry: SEntry): List<RelatedEntryGroup> {
        require(entry.type == EntryType.MANGA) {
            "Legacy manga source only supports manga entries"
        }
        val entries = runExtensionCode { legacyRelatedSource.fetchRelatedMangaList(entry.toSManga()) }.map {
            it.toSEntry(fallback = null)
        }
        return listOf(RelatedEntryGroup(title = null, entries = entries))
    }
}

internal open class LegacyMangaRelatedCatalogueSourceAdapter(
    source: CatalogueSource,
) : LegacyMangaCatalogueSourceAdapter(source), LegacyRelatedEntriesBridge {

    override val legacyRelatedSource: CatalogueSource get() = source as CatalogueSource
}

/**
 * Wraps a legacy manga [HttpSource] and exposes Entry-era browser capabilities.
 */
open class LegacyMangaWebViewCatalogueSourceAdapter(
    source: HttpSource,
) : LegacyMangaCatalogueSourceAdapter(source), ResumableEntryImageSource, ChapterWebViewSource, SourceHomePage {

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

internal open class LegacyMangaRelatedWebViewCatalogueSourceAdapter(
    source: HttpSource,
) : LegacyMangaWebViewCatalogueSourceAdapter(source), LegacyRelatedEntriesBridge {

    override val legacyRelatedSource: CatalogueSource get() = source as CatalogueSource
}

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

/**
 * Wraps a legacy manga source that is both a [CatalogueSource] and a
 * [LegacyConfigurableSource].
 */
open class LegacyMangaConfigurableCatalogueSourceAdapter(
    source: CatalogueSource,
) : LegacyMangaCatalogueSourceAdapter(source), ConfigurableSource {

    private val configurableSource: LegacyConfigurableSource
        get() = source as LegacyConfigurableSource

    override fun setupPreferenceScreen(screen: PreferenceScreen) {
        runExtensionCode { configurableSource.setupPreferenceScreen(screen) }
    }
}

internal open class LegacyMangaRelatedConfigurableCatalogueSourceAdapter(
    source: CatalogueSource,
) : LegacyMangaConfigurableCatalogueSourceAdapter(source), LegacyRelatedEntriesBridge {

    override val legacyRelatedSource: CatalogueSource get() = source as CatalogueSource
}

/**
 * Wraps a legacy manga [HttpSource] that also has source preferences.
 */
open class LegacyMangaWebViewConfigurableCatalogueSourceAdapter(
    source: HttpSource,
) : LegacyMangaConfigurableCatalogueSourceAdapter(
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

internal open class LegacyMangaRelatedWebViewConfigurableCatalogueSourceAdapter(
    source: HttpSource,
) : LegacyMangaWebViewConfigurableCatalogueSourceAdapter(source), LegacyRelatedEntriesBridge {

    override val legacyRelatedSource: CatalogueSource get() = source as CatalogueSource
}

/**
 * Adapts a legacy manga [Source] to the unified source contract.
 *
 * The returned instance implements [EntryCatalogueSource] and/or
 * [ConfigurableSource] when the legacy source supports those capabilities.
 */
fun Source.asUnifiedSource(): UnifiedSource {
    val unmetered = this is LegacyUnmeteredSource
    return when {
        this is HttpSource && this is LegacyConfigurableSource && hasDirectRelatedMangaSupport() ->
            if (unmetered) {
                LegacyMangaUnmeteredRelatedWebViewConfigurableCatalogueSourceAdapter(this)
            } else {
                LegacyMangaRelatedWebViewConfigurableCatalogueSourceAdapter(this)
            }
        this is HttpSource && hasDirectRelatedMangaSupport() ->
            if (unmetered) {
                LegacyMangaUnmeteredRelatedWebViewCatalogueSourceAdapter(this)
            } else {
                LegacyMangaRelatedWebViewCatalogueSourceAdapter(this)
            }
        this is CatalogueSource && this is LegacyConfigurableSource && hasDirectRelatedMangaSupport() ->
            if (unmetered) {
                LegacyMangaUnmeteredRelatedConfigurableCatalogueSourceAdapter(this)
            } else {
                LegacyMangaRelatedConfigurableCatalogueSourceAdapter(this)
            }
        this is CatalogueSource && hasDirectRelatedMangaSupport() ->
            if (unmetered) {
                LegacyMangaUnmeteredRelatedCatalogueSourceAdapter(this)
            } else {
                LegacyMangaRelatedCatalogueSourceAdapter(this)
            }
        this is HttpSource && this is LegacyConfigurableSource ->
            if (unmetered) {
                LegacyMangaUnmeteredWebViewConfigurableCatalogueSourceAdapter(this)
            } else {
                LegacyMangaWebViewConfigurableCatalogueSourceAdapter(this)
            }
        this is HttpSource ->
            if (unmetered) {
                LegacyMangaUnmeteredWebViewCatalogueSourceAdapter(this)
            } else {
                LegacyMangaWebViewCatalogueSourceAdapter(this)
            }
        this is CatalogueSource && this is LegacyConfigurableSource ->
            if (unmetered) {
                LegacyMangaUnmeteredConfigurableCatalogueSourceAdapter(this)
            } else {
                LegacyMangaConfigurableCatalogueSourceAdapter(this)
            }
        this is CatalogueSource ->
            if (unmetered) {
                LegacyMangaUnmeteredCatalogueSourceAdapter(this)
            } else {
                LegacyMangaCatalogueSourceAdapter(this)
            }
        this is LegacyConfigurableSource ->
            if (unmetered) {
                LegacyMangaUnmeteredConfigurableSourceAdapter(this)
            } else {
                LegacyMangaConfigurableSourceAdapter(this)
            }
        unmetered -> LegacyMangaUnmeteredSourceAdapter(this)
        else -> LegacyMangaSourceAdapter(this)
    }
}

private fun CatalogueSource.hasDirectRelatedMangaSupport(): Boolean {
    if (disableRelatedMangas || !supportsRelatedMangas) return false

    return generateSequence(javaClass as Class<*>?) { it.superclass }
        .takeWhile { it != HttpSource::class.java && it != Any::class.java }
        .any { type ->
            type.declaredMethods.any { method ->
                method.name == "fetchRelatedMangaList" &&
                    method.parameterTypes.size == 2 &&
                    method.parameterTypes[0] == SManga::class.java &&
                    method.parameterTypes[1] == Continuation::class.java
            }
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
    it.status = status
    it.thumbnailUrl = thumbnail_url
    it.backgroundUrl = banner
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
    it.status = status
    it.thumbnail_url = thumbnailUrl
    it.banner = backgroundUrl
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
