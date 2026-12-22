package app.katari.entry.interactions.source

import eu.kanade.tachiyomi.source.entry.EntryUriType
import eu.kanade.tachiyomi.source.entry.ResolvableSource
import eu.kanade.tachiyomi.source.entry.SEntryChapter
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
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
) : EntryDeepLinkFeature {

    override suspend fun sourcesFor(uri: String): Set<Long> {
        // A link that starts the app would otherwise find no source to open it
        sourceManager.awaitInitialized()
        return sourceManager.getAll()
            .filterIsInstance<ResolvableSource>()
            .filter { recognises(it, uri) }
            .mapTo(mutableSetOf()) { it.id }
    }

    /** One source failing to tell mustn't keep the others from opening the link. */
    private fun recognises(source: ResolvableSource, uri: String): Boolean = try {
        source.getUriType(uri) != EntryUriType.Unknown
    } catch (error: Exception) {
        logcat(LogPriority.ERROR, error) { "${source.name} couldn't tell whether it opens a link" }
        false
    }

    override suspend fun resolve(uri: String, sourceId: Long): EntryDeepLinkResolution = try {
        val source = sourceManager.get(sourceId) as? ResolvableSource ?: throw SourceNotInstalledException()
        val resolved = source.resolveUri(uri)
        if (resolved == null) {
            EntryDeepLinkResolution.NothingFound
        } else {
            val entry = networkToLocalEntry(resolved.entry.toEntry(source.id))
            EntryDeepLinkResolution.Resolved(entry, resolved.chapter?.let { getChapter(it, entry) }?.id)
        }
    } catch (error: Exception) {
        if (error is CancellationException) throw error
        logcat(LogPriority.ERROR, error) { "Failed to open a link" }
        EntryDeepLinkResolution.Failed(error)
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
