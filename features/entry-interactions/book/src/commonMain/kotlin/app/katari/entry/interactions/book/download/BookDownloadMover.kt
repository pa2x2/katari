package app.katari.entry.interactions.book.download

import app.katari.entry.interactions.download.EntryChapterMove
import kotlinx.coroutines.CancellationException
import logcat.LogPriority
import tachiyomi.core.common.storage.openInputStream
import tachiyomi.core.common.storage.openOutputStream
import tachiyomi.core.common.util.lang.withIOContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.service.SourceManager
import java.io.IOException

/**
 * Moves book downloads to where their chapters look for them now. A package is found by the series and chapter its
 * verified manifest names, so it is written again with a manifest that names the new ones, and the former one is
 * deleted once that is verified.
 */
internal class BookDownloadMover(
    private val provider: BookDownloadProvider,
    private val cache: BookDownloadCache,
    private val sourceManager: SourceManager,
) {
    /** See [app.katari.entry.interactions.download.EntryDownloadProcessor.moveDownloads]. */
    suspend fun move(from: Entry, to: Entry, moves: List<EntryChapterMove>) = withIOContext {
        cache.ensureInitialized()
        val sourceName = sourceManager.getOrStub(to.source).name
        moves.forEach { move ->
            val formerKey = BookDownloadPackageKey(from.source, from.url, move.former.url)
            val currentKey = BookDownloadPackageKey(to.source, to.url, move.current.url)
            if (formerKey == currentKey || !cache.isDownloaded(formerKey)) return@forEach
            val former = cache.getVerified(formerKey) ?: return@forEach
            val moved = if (cache.isDownloaded(currentKey)) {
                emptyList()
            } else {
                listOf(rewrite(former, sourceName, to, move) ?: return@forEach)
            }
            if (!former.directory.delete()) {
                logcat(LogPriority.ERROR) { "Failed to delete the former book download: ${former.directory.name}" }
            }
            cache.replace(listOf(formerKey), moved)
        }
        provider.deleteEntryDirectoryIfEmpty(sourceManager.getOrStub(from.source).name, from)
    }

    private fun rewrite(
        former: VerifiedBookDownloadPackage,
        sourceName: String,
        entry: Entry,
        move: EntryChapterMove,
    ): VerifiedBookDownloadPackage? {
        val staging = provider.beginPackage(sourceName, entry, move.current).getOrThrow()
        return try {
            former.manifest.resources.forEach { resource ->
                val target = staging.directory.createFile(resource.fileName)
                    ?: throw IOException("Unable to create ${resource.fileName}")
                target.openOutputStream().use { output ->
                    former.resources.getValue(resource.id).openInputStream().use { it.copyTo(output) }
                }
            }
            val manifest = former.manifest.copy(
                sourceId = entry.source,
                entryId = entry.id,
                entryTitle = entry.title,
                entryUrl = entry.url,
                childId = move.current.id,
                childTitle = move.current.name,
                childUrl = move.current.url,
            )
            provider.completePackage(staging, manifest).getOrThrow()
        } catch (e: CancellationException) {
            staging.directory.delete()
            throw e
        } catch (e: Exception) {
            staging.directory.delete()
            logcat(LogPriority.ERROR, e) { "Failed to move book download: ${former.directory.name}" }
            null
        }
    }
}
