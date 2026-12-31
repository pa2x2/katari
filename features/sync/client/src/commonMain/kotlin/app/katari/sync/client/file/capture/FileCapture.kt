package app.katari.sync.client.file.capture

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.file.local.FileOwner
import app.katari.sync.client.file.local.OwnedFiles
import app.katari.sync.client.file.local.dataGroup
import app.katari.sync.client.file.local.stored
import app.katari.sync.client.kind.addedsubtitle.AddedSubtitleKind
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.font.ImportedFontKind
import app.katari.sync.client.kind.upscaler.UpscalerModelKind
import app.katari.sync.client.preference.SyncPreferences
import app.katari.sync.client.record.FieldStamps
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.payload.SyncedFile
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.domain.source.identity.SourceIdScheme
import kotlin.time.Clock

/**
 * Records changes to custom covers, imported fonts, and added subtitles' and upscaling models' files as edits of the
 * records that name them, while sync is on, as the capture triggers do for rows: the database never sees these files. It listens to the app's
 * file store itself ([app.katari.sync.client.file.local.LocalFileStore.watch]), so a change made from any screen is
 * heard; with sync off nothing listens.
 *
 * A change is told apart by content: the file now in place is compared with what sync last saw there and with what
 * the owner's record names. A file sync put there itself, or a change back to what the record names, is no edit; any
 * other content is the person's, recorded with the time it was heard and queued for upload. Local-source entries'
 * covers never sync (D016).
 *
 * Files of a kind this device doesn't sync ([FileCategory.dataGroup]) are left alone, neither recorded nor uploaded;
 * [rescan] records what changed among them meanwhile once the device syncs them again.
 */
@Inject
@SingleIn(AppScope::class)
class FileCapture(
    private val handler: DatabaseHandler,
    private val files: OwnedFiles,
    private val preferences: SyncPreferences,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var running: Running? = null

    /** Starts listening, unless it already does. Changes are heard from the moment this returns. */
    fun start() {
        synchronized(this) { if (running == null) running = listen() }
    }

    private fun listen(): Running {
        val heard = Channel<Heard>(Channel.UNLIMITED)
        val watch = files.watch { owner -> heard.trySend(Change(owner)) }
        val recording = scope.launch {
            val unrecorded = LinkedHashMap<FileOwner, Change>()
            for (next in heard) {
                if (next is Change) {
                    // The file is read when recorded, so a later change of the same file stands for an earlier one
                    unrecorded.remove(next.owner)
                    unrecorded[next.owner] = next
                }
                recordEach(unrecorded)
                if (next is Flush) next.done.complete(Unit)
            }
        }
        return Running(watch, heard, recording)
    }

    /**
     * Returns once every change heard so far is recorded, so a drain after it sees them; at once when not listening.
     * Changes the database failed to take are not waited for; they are tried again at the next change or flush.
     */
    suspend fun flush() {
        val flush = Flush()
        val queued = synchronized(this) { running?.heard?.trySend(flush)?.isSuccess == true }
        if (queued) flush.done.await()
    }

    /** Stops listening; changes heard but not recorded yet are dropped, as sync is off. */
    fun stop() {
        val stopped = synchronized(this) { running.also { running = null } } ?: return
        stopped.watch.close()
        stopped.recording.cancel()
    }

    /**
     * Records what changed in [category]'s files while this device didn't sync them, of every owner with a file here and
     * every owner sync knew the file of. A file still as sync last placed it takes what its record names now, as does
     * one last written before that was set elsewhere. One that is gone was removed while the device kept its files to
     * itself, or is only out of reach, so it is fetched again rather than removed from the account.
     */
    suspend fun rescan(category: FileCategory) {
        val known = handler.await { sync_filesQueries.ownersOf(category.stored).awaitAsList() }
            .map { FileOwner.of(category, LocalRef(it)) }
        val present = when (category) {
            FileCategory.COVER -> handler.await { sync_filesQueries.syncedEntryIds().awaitAsList() }
                .map { FileOwner.CustomCover(it) }
            FileCategory.FONT -> handler.await { sync_local_rowsQueries.profiles().awaitAsList() }
                .flatMap { profile -> files.locked { fonts(profile._id) }.map { FileOwner.Font(profile._id, it) } }
            FileCategory.SUBTITLE -> handler.await { episode_added_subtitlesQueries.ids().awaitAsList() }
                .map { FileOwner.AddedSubtitle(it) }
            FileCategory.UPSCALER -> files.locked { upscalers() }.map { FileOwner.Upscaler(it) }
            FileCategory.LOCAL_TITLE -> emptyList()
        }
        val queued = synchronized(this) {
            val heard = running?.heard ?: return@synchronized false
            (known + present).distinct().all { heard.trySend(Change(it, rescanned = true)).isSuccess }
        }
        if (queued) flush()
    }

    /** Records [unrecorded], each removed once recorded; one the database fails to take stays for the next try. */
    private suspend fun recordEach(unrecorded: MutableMap<FileOwner, Change>) {
        unrecorded.values.toList().forEach { change ->
            try {
                record(change)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Couldn't record a change of ${change.owner}" }
                return@forEach
            }
            unrecorded.remove(change.owner)
        }
    }

    private suspend fun record(change: Change) {
        files.locked {
            val now = content(change.owner)
            val changedAt = if (change.rescanned) {
                minOf(file(change.owner)?.lastModified() ?: 0, change.heardAt)
            } else {
                change.heardAt
            }
            handler.await(inTransaction = true) { record(change, now, changedAt) }
        }
    }

    private suspend fun Database.record(change: Change, now: SyncedFile?, changedAt: Long) {
        if (!sync_stateQueries.get().awaitAsOne().enabled) return
        val owner = change.owner
        val category = owner.category.stored
        val ref = owner.ref.json
        val row = sync_filesQueries.get(category, ref).awaitAsOneOrNull()
        if (!ownerSyncs(owner)) {
            // The entry is gone, or never syncs; its record keeps the cover it names (D013, KEEP). Or the profile is
            // gone, whose deletion stands for its fonts', as for its other rows (CaptureTrigger.owners)
            if (row != null) sync_filesQueries.delete(category, ref)
            return
        }
        if (!preferences.choices().syncs(owner.category.dataGroup)) return
        when {
            row == null && now == null -> return
            row != null && now?.sha256 == row.placed_sha256 -> return
            row != null && now?.sha256 == row.wanted_sha256 -> {
                sync_filesQueries.setPlaced(sha256 = now?.sha256, category = category, owner = ref)
                return
            }
            row != null && change.rescanned && (now == null || changedAt <= setAt(owner)) -> {
                sync_filesQueries.setPlaced(sha256 = now?.sha256, category = category, owner = ref)
                return
            }
        }
        sync_filesQueries.holds(category = category, owner = ref, sha256 = now?.sha256, size = now?.size ?: 0)
        if (now != null) sync_filesQueries.queueUpload(category, now.sha256, now.size)
        val fields = when (owner) {
            is FileOwner.CustomCover -> EntryKind.CUSTOM_COVER_FIELDS
            is FileOwner.AddedSubtitle -> AddedSubtitleKind.FILE_FIELDS
            is FileOwner.Font, is FileOwner.Upscaler -> FieldStamps.EVERY_FIELD
        }
        if (change.rescanned) {
            sync_outboxQueries.recordFieldEditFoundLater(owner.kind.name, ref, fields, changedAt)
        } else {
            sync_outboxQueries.recordFieldEdit(owner.kind.name, ref, fields, changedAt)
        }
    }

    /** When the file [owner]'s record names was set, in epoch milliseconds; 0 where that isn't known. */
    private suspend fun Database.setAt(owner: FileOwner): Long {
        val kind = owner.kind
        val record = sync_recordsQueries.getByLocalRef(kind.name, owner.ref.json).awaitAsOneOrNull() ?: return 0
        return kind.fileSetAt(record.payload)
    }

    private fun <P : Any> SyncedKind<P>.fileSetAt(payload: ByteArray): Long =
        fileSetAt(decode(payload))?.physicalMillis ?: 0

    private val FileOwner.kind: SyncedKind<*>
        get() = when (this) {
            is FileOwner.CustomCover -> EntryKind
            is FileOwner.Font -> ImportedFontKind
            is FileOwner.AddedSubtitle -> AddedSubtitleKind
            is FileOwner.Upscaler -> UpscalerModelKind
        }

    private suspend fun Database.ownerSyncs(owner: FileOwner): Boolean = when (owner) {
        is FileOwner.CustomCover -> sync_local_rowsQueries.entryRow(owner.entryId).awaitAsOneOrNull()
            ?.let { it.id_scheme != SourceIdScheme.LOCAL.key } == true
        is FileOwner.Font -> sync_local_rowsQueries.profileUuid(owner.profileId).awaitAsOneOrNull() != null
        is FileOwner.AddedSubtitle -> sync_local_rowsQueries.addedSubtitleRow(owner.subtitleId).awaitAsOneOrNull() !=
            null
        is FileOwner.Upscaler -> true
    }

    private sealed interface Heard

    private class Change(val owner: FileOwner, val rescanned: Boolean = false) : Heard {
        val heardAt: Long = Clock.System.now().toEpochMilliseconds()
    }

    private class Flush : Heard {
        val done = CompletableDeferred<Unit>()
    }

    private class Running(val watch: AutoCloseable, val heard: Channel<Heard>, val recording: Job)
}
