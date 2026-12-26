package app.katari.entry.interactions.download.host

import app.katari.entry.interactions.download.runtime.EntryDownloadSourceAccess
import tachiyomi.domain.source.model.UnifiedStubSource
import tachiyomi.domain.source.service.SourceManager
import tachiyomi.domain.source.service.awaitInitialized
import tachiyomi.source.local.LocalSource
import tachiyomi.source.local.server.LocalTitlePlaces

internal class SourceManagerEntryDownloadSourceAccessResolver(
    private val sourceManager: SourceManager,
    private val localTitles: LocalTitlePlaces,
) : EntryDownloadSourceAccessResolver {
    override fun resolve(sourceIds: Set<Long>): EntryDownloadSourceAccess {
        val hasLocalOrStub = sourceIds.any { sourceId ->
            if (sourceId == LocalSource.ID) {
                // The files are here already unless the sync server has some
                localTitles.titles.isEmpty()
            } else {
                sourceManager.get(sourceId).let { it == null || it is UnifiedStubSource }
            }
        }
        return if (hasLocalOrStub) {
            EntryDownloadSourceAccess.LOCAL_OR_STUB
        } else {
            EntryDownloadSourceAccess.REMOTE
        }
    }

    // A download from a library update notification can start the process, before the sources have loaded
    override suspend fun resolveLoaded(sourceIds: Set<Long>): EntryDownloadSourceAccess {
        sourceManager.awaitInitialized()
        return resolve(sourceIds)
    }
}
