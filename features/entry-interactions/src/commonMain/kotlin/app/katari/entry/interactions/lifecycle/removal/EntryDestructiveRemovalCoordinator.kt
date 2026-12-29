package app.katari.entry.interactions.lifecycle.removal

import app.katari.entry.interactions.download.EntryDownloadMaintenanceFeature
import app.katari.entry.interactions.download.maintenance.EntryDownloadRemovalCollector
import app.katari.entry.interactions.lifecycle.EntryLifecycleConsequenceFailure
import app.katari.entry.interactions.lifecycle.attempt
import app.katari.entry.interactions.lifecycle.removal.host.EntryDestructiveRemovalCommit
import app.katari.entry.interactions.lifecycle.removal.host.EntryDestructiveRemovalCustomCoverHost
import app.katari.entry.interactions.lifecycle.removal.host.EntryDestructiveRemovalHost
import app.katari.entry.interactions.merge.EntryMergeLibraryLifecycleFeature
import kotlinx.coroutines.CancellationException
import tachiyomi.domain.entry.model.Entry

/**
 * Deletes entries. Inside the delete transaction their downloads are collected and they leave their merge groups;
 * custom covers and downloads are removed after the delete commits, and those failures are reported.
 */
internal class EntryDestructiveRemovalCoordinator(
    private val host: EntryDestructiveRemovalHost,
    private val mergeLibraryLifecycle: () -> EntryMergeLibraryLifecycleFeature,
    private val downloads: () -> EntryDownloadMaintenanceFeature,
    private val customCoverHost: EntryDestructiveRemovalCustomCoverHost,
) : EntryDestructiveRemovalFeature {
    override val isOffered: Boolean = true

    override suspend fun remove(entries: List<Entry>): EntryDestructiveRemovalResult {
        val rows = try {
            deleteRows(entries) ?: return EntryDestructiveRemovalResult.NoChange
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            return EntryDestructiveRemovalResult.Failed(entries, error)
        }
        return EntryDestructiveRemovalResult.Removed(rows.entries, removeFiles(rows))
    }

    override suspend fun removeRows(entries: List<Entry>): suspend () -> List<EntryLifecycleConsequenceFailure> {
        val rows = deleteRows(entries) ?: return { emptyList() }
        return { removeFiles(rows) }
    }

    /** Null when there was nothing to delete. */
    private suspend fun deleteRows(entries: List<Entry>): DeletedRows? {
        val requested = entries.distinctBy { it.profileId to it.id }
        if (requested.isEmpty()) return null
        val removedDownloads = EntryDownloadRemovalCollector(downloads)
        val commit = host.remove(requested = requested) { persisted ->
            persisted.groupBy(Entry::type).values.forEach { typedEntries ->
                removedDownloads.prepare(typedEntries)
                val result = mergeLibraryLifecycle().entriesRemovedFromLibrary(typedEntries)
                check(result.unresolvedGroupCount == 0) {
                    "Merge membership changed during destructive Entry removal"
                }
            }
        }
        return when (commit) {
            is EntryDestructiveRemovalCommit.Applied -> DeletedRows(commit.entries, removedDownloads)
            EntryDestructiveRemovalCommit.NoChange -> null
            EntryDestructiveRemovalCommit.Conflict -> error("Entries changed before destructive removal")
        }
    }

    private suspend fun removeFiles(rows: DeletedRows): List<EntryLifecycleConsequenceFailure> {
        val failures = mutableListOf<EntryLifecycleConsequenceFailure>()
        rows.entries.groupBy(Entry::type).forEach { (type, typedEntries) ->
            failures.attempt("entry.custom-cover.destructive-removal") {
                typedEntries.forEach { entry -> customCoverHost.removeCustomCover(entry) }
            }
            failures.attempt("entry.download.maintenance.destructive-removal") { rows.downloads.apply(type) }
        }
        return failures
    }

    private class DeletedRows(val entries: List<Entry>, val downloads: EntryDownloadRemovalCollector)
}
