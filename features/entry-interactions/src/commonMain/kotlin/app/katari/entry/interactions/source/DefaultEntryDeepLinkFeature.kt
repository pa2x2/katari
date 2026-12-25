package app.katari.entry.interactions.source

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchResult
import eu.kanade.tachiyomi.source.entry.EntryUriType
import eu.kanade.tachiyomi.source.entry.ResolvableSource
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import eu.kanade.tachiyomi.source.entry.UnifiedSource
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.chapter.model.NoChaptersException
import tachiyomi.domain.entry.adapter.toEntry
import tachiyomi.domain.entry.interactor.NetworkToLocalEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.model.EntryChapter
import tachiyomi.domain.entry.repository.EntryChapterRepository
import tachiyomi.domain.source.model.SourceNotInstalledException
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.awaitInitialized

internal class DefaultEntryDeepLinkFeature(
    private val sourceManager: SourceManager,
    private val networkToLocalEntry: NetworkToLocalEntry,
    private val entryChapterRepository: EntryChapterRepository,
    private val sourceRefresh: EntrySourceRefreshFeature,
    private val sourceHome: EntrySourceHomeFeature,
    private val catalogue: EntryCatalogueFeature,
) : EntryDeepLinkFeature {

    override fun siteOf(uri: String): String? = uri.toHttpUrlOrNull()?.host?.removePrefix("www.")

    override suspend fun sourcesFor(uri: String): Set<Long> {
        // A link that starts the app would otherwise find no source to open it
        sourceManager.awaitInitialized()
        val sources = sourceManager.getAll()
        val site = siteOf(uri)
        return sources
            .filter { it is ResolvableSource && recognises(it, uri) }
            .ifEmpty { sources.filter { site != null && isAt(site, it) } }
            .mapTo(mutableSetOf()) { it.id }
    }

    private fun isAt(site: String, source: UnifiedSource): Boolean {
        val home = sourceHome.resolve(source.id) as? EntrySourceHomeResolution.Available ?: return false
        return siteOf(home.url) == site
    }

    /** One source failing to tell mustn't keep the others from opening the link. */
    private fun recognises(source: ResolvableSource, uri: String): Boolean = try {
        source.getUriType(uri) != EntryUriType.Unknown
    } catch (error: Exception) {
        logcat(LogPriority.ERROR, error) { "${source.name} couldn't tell whether it opens a link" }
        false
    }

    override suspend fun resolve(uri: String, sourceId: Long): EntryDeepLinkResolution = try {
        val source = sourceManager.get(sourceId) ?: throw SourceNotInstalledException()
        if (source is ResolvableSource && recognises(source, uri)) {
            open(source, uri)
        } else {
            searchFor(uri, sourceId)
        }
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        logcat(LogPriority.ERROR, error) { "Failed to open a link" }
        EntryDeepLinkResolution.Failed(error)
    }

    private suspend fun open(source: ResolvableSource, uri: String): EntryDeepLinkResolution {
        val resolved = source.resolveUri(uri) ?: return EntryDeepLinkResolution.NothingFound
        val entry = networkToLocalEntry(resolved.entry.toEntry(source.id))
        return EntryDeepLinkResolution.Resolved(entry, resolved.chapter?.let { getChapter(it, entry) }?.id)
    }

    private suspend fun searchFor(uri: String, sourceId: Long): EntryDeepLinkResolution =
        when (val result = catalogue.search(EntryCatalogueSearchRequest(sourceId, uri))) {
            is EntryCatalogueSearchResult.Success -> when (result.entries.size) {
                0 -> EntryDeepLinkResolution.NothingFound
                1 -> EntryDeepLinkResolution.Resolved(networkToLocalEntry(result.entries.single()))
                else -> EntryDeepLinkResolution.SeveralFound
            }
            is EntryCatalogueSearchResult.Unavailable -> throw SourceNotInstalledException()
            is EntryCatalogueSearchResult.Failed -> throw result.cause
        }

    private suspend fun getChapter(sourceChild: SEntryChapter, entry: Entry): EntryChapter? {
        return entryChapterRepository.getChapterByUrlAndEntryId(sourceChild.url, entry.id)
            ?: when (
                val refresh = sourceRefresh.refresh(
                    EntrySourceRefreshRequest(
                        entry,
                        manual = false,
                    ),
                )
            ) {
                // What the refresh stored, which is more than the new releases it reports, as the back catalogue
                is EntrySourceRefreshResult.Refreshed ->
                    entryChapterRepository.getChapterByUrlAndEntryId(sourceChild.url, entry.id)
                is EntrySourceRefreshResult.SourceUnavailable -> throw SourceNotInstalledException()
                is EntrySourceRefreshResult.Failed -> when (val reason = refresh.reason) {
                    EntrySourceRefreshFailure.NoChildren -> throw NoChaptersException()
                    is EntrySourceRefreshFailure.Operation -> throw reason.error
                }
            }
    }
}
