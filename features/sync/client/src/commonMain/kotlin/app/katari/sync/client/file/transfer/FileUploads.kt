package app.katari.sync.client.file.transfer

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.file.local.OwnedFiles
import app.katari.sync.client.file.local.contentOf
import app.katari.sync.client.file.local.dataGroup
import app.katari.sync.client.file.local.fileCategoryOf
import app.katari.sync.client.file.local.stored
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.server.SyncServerClient
import app.katari.sync.client.server.UploadResult
import app.katari.sync.client.server.asUploadSource
import app.katari.sync.protocol.file.FileReference
import dev.zacsweers.metro.Inject
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.DatabaseHandler
import java.io.File
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days

/**
 * Gets this device's custom covers and fonts to the server before the records naming them (D016, D022), so the server
 * never holds a record whose file it lacks, and the file never waits there unnamed long enough to be removed.
 *
 * The server is asked first ([SyncServerClient.claimFiles]), which also keeps every file asked about for a day, past
 * the push that follows. A file it has goes no further; one it lacks is uploaded from whichever file in place here
 * holds it, when files may move ([FileTransferRule]). One that must wait for Wi-Fi stays queued in `sync_file_uploads`,
 * and only the records naming it wait with it. An upload cut off midway carries on from there in the next sync.
 *
 * A file of a kind the server is too old to know ([SyncServerClient.takes]) stays queued the same way, until the server
 * is updated.
 *
 * A file the server, or a proxy in front of it, refuses as too large holds back no record: its records go without it,
 * and other devices find it missing on the server, as they would a file the server lost. It stays queued, reported
 * ([app.katari.sync.client.status.SyncStatus.Files.refusedAsTooLarge]) and offered again only a day later, when the
 * server's limit may have been raised, never on every sync. One that doesn't fit in what the account can store holds
 * back no record either, and is uploaded as soon as the server says there is room for it.
 */
@Inject
class FileUploads(
    private val handler: DatabaseHandler,
    private val files: OwnedFiles,
    private val rule: FileTransferRule,
    private val preferences: SyncPreferences,
) {
    /**
     * Makes sure the server has [references], and returns those it lacks that this device must still upload. A file the
     * server lacks that no file here holds any more is not waited for: the record naming it was changed since, or the
     * file was lost with a server everywhere. Nor is one the server refused as too large or has no room for.
     */
    suspend fun ensure(
        client: SyncServerClient,
        references: Collection<FileReference>,
        onSettled: (Int) -> Unit = {},
    ): Set<FileReference> {
        val (asked, unknown) = references.distinct().partition { client.takes(it.category) }
        val waiting = unknown.mapTo(HashSet()) { queue(it) }
        if (unknown.isNotEmpty()) onSettled(unknown.size)
        if (asked.isEmpty()) return waiting
        val claim = client.claimFiles(asked)
        val missing = claim.missing.toHashSet()
        var room = claim.storageLeft ?: Long.MAX_VALUE
        asked.filterNot(missing::contains).forEach { uploaded(it) }
        onSettled(asked.size - missing.size)
        missing.forEach { reference ->
            val source = heldHere(reference)
            when {
                source == null -> uploaded(reference)
                refusedLately(reference) -> Unit
                reference.size > room -> queueForRoom(reference)
                !rule.allowsNow() -> waiting += queue(reference)
                else -> when (client.uploadFile(reference, source.asUploadSource())) {
                    UploadResult.STORED -> {
                        uploaded(reference)
                        room -= reference.size
                    }
                    // Capture records the change, and the sync that starts looks again
                    UploadResult.CHANGED, UploadResult.UNREADABLE -> waiting += queue(reference)
                    UploadResult.TOO_LARGE -> refuse(reference)
                    UploadResult.STORAGE_FULL -> queueForRoom(reference)
                }
            }
            onSettled(1)
        }
        return waiting
    }

    /**
     * Offers every queued file, such as the files a full resync found the server may have lost, reporting how many of
     * them are settled to [progress]. One refused as too large within the last day waits. One that only parts this
     * device doesn't sync hold is dropped: it goes with its record once they sync.
     */
    suspend fun offerQueued(client: SyncServerClient, progress: (done: Long, total: Long) -> Unit) {
        val refusedAfter = Clock.System.now().toEpochMilliseconds() - RETRY_REFUSED.inWholeMilliseconds
        val queued = handler.await { sync_filesQueries.uploads(Long.MAX_VALUE, refusedAfter).awaitAsList() }
            .map { FileReference(fileCategoryOf(it.category), it.sha256, it.size) }
        val (offered, kept) = queued.partition { syncsHere(it) }
        kept.forEach { uploaded(it) }
        var settled = 0L
        val _ = ensure(client, offered) { count ->
            settled += count
            progress(settled, offered.size.toLong())
        }
    }

    private suspend fun syncsHere(reference: FileReference): Boolean {
        val choices = preferences.choices()
        if (!choices.syncs(reference.category.dataGroup)) return false
        return owners(reference).any { owner ->
            val profile = handler.await {
                val entryId = when (owner) {
                    is FileOwner.CustomCover -> owner.entryId
                    is FileOwner.AddedSubtitle ->
                        sync_local_rowsQueries.addedSubtitleRow(owner.subtitleId).awaitAsOneOrNull()?.entry_id
                    is FileOwner.Font ->
                        return@await sync_local_rowsQueries.profileUuid(owner.profileId).awaitAsOneOrNull()
                    is FileOwner.Upscaler -> return@await null
                }
                entryId?.let { sync_local_rowsQueries.entryRow(it).awaitAsOneOrNull() }?.profile_uuid
            }
            profile == null || choices.syncsProfile(profile)
        }
    }

    /** The owners here whose file in place was [reference] when sync last looked. */
    private suspend fun owners(reference: FileReference): List<FileOwner> =
        handler.await { sync_filesQueries.placedAs(reference.category.stored, reference.sha256).awaitAsList() }
            .map { FileOwner.of(reference.category, LocalRef(it.owner)) }

    /** A file in place here that holds [reference] now, checked by its content. */
    private suspend fun heldHere(reference: FileReference): File? {
        return owners(reference).firstNotNullOfOrNull { owner ->
            files.locked { file(owner)?.takeIf { contentOf(it).sha256 == reference.sha256 } }
        }
    }

    private suspend fun queue(reference: FileReference): FileReference {
        handler.await { sync_filesQueries.queueUpload(reference.category.stored, reference.sha256, reference.size) }
        return reference
    }

    private suspend fun queueForRoom(reference: FileReference) {
        handler.await { sync_filesQueries.queueForRoom(reference.category.stored, reference.sha256, reference.size) }
    }

    private suspend fun refusedLately(reference: FileReference): Boolean {
        val since = handler.await {
            sync_filesQueries.refusedSince(reference.category.stored, reference.sha256).awaitAsOneOrNull()
        }?.refused_since ?: return false
        return Clock.System.now().toEpochMilliseconds() - since < RETRY_REFUSED.inWholeMilliseconds
    }

    private suspend fun refuse(reference: FileReference) {
        logcat(LogPriority.WARN) { "The sync server refused ${reference.category} ${reference.sha256} as too large" }
        val now = Clock.System.now().toEpochMilliseconds()
        handler.await {
            sync_filesQueries.refuse(reference.category.stored, reference.sha256, reference.size, now)
        }
    }

    private suspend fun uploaded(reference: FileReference) {
        handler.await { sync_filesQueries.uploaded(reference.category.stored, reference.sha256) }
    }

    private companion object {
        val RETRY_REFUSED = 1.days
    }
}
