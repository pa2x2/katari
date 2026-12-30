package app.katari.sync.client.restore

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplySession
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.kind.setting.ProfileSettings
import app.katari.sync.client.kind.setting.SharedSettings
import app.katari.sync.client.kind.setting.SourceSettingKind
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.outbox.OutboxDrain
import app.katari.sync.client.record.FieldStamps
import app.katari.sync.client.record.LocalRead
import app.katari.sync.client.record.LocalReads
import app.katari.sync.client.record.LocalRef
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.run.SyncRuns
import app.katari.sync.client.setting.capture.SettingsCapture
import app.katari.sync.client.setting.read.SettingReads
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.payload.Tombstone
import dev.zacsweers.metro.Inject
import eu.kanade.tachiyomi.data.backup.restore.RollbackScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler

/**
 * Restoring a backup on a synced device (D046, D046a).
 *
 * [restoreOnThisDevice] counts what the restore writes as changes made when the backup was made: each row and
 * preference it leaves is recorded with the backup's creation time and merged with this device's copy, which holds
 * what other devices changed since, and the row is written back from the result. So an edit made anywhere after the
 * backup survives the restore, and the backup fills in only what is older or missing. That includes removals, unless
 * the person asks for what was removed back ([RemovedSinceBackup]).
 *
 * [rollBack] returns the whole account to the backup: it empties the person's data in the profiles the backup holds
 * ([RollbackRows]), restores the backup and records both at once as edits made when it ends. Every record the backup
 * doesn't have is deleted and every one it has is written, both after every edit made before, so the backup's data
 * wins everywhere, while an edit a device makes after hearing of the rollback wins over it again. Data the backup
 * doesn't hold is left as it is, and reading statistics stay, being kept as last synced everywhere.
 */
@Inject
class RestoreStamping(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
    private val capture: SettingsCapture,
    private val settings: SettingReads,
    private val runs: SyncRuns,
    private val drain: OutboxDrain,
    private val rollback: RollbackRows,
) {
    /**
     * Runs [restore], which restores a backup created at [backupCreatedAt] (epoch milliseconds), and records what it
     * wrote as changes made then, whether it completes, fails or is cancelled. Without sync it only runs [restore].
     * [bringBackRemoved] says whether what was removed since the backup comes back everywhere. Returns how many titles
     * stay out of the Library for having been removed.
     *
     * No sync run goes on meanwhile: a pull would apply records over rows the restore wrote before they are merged.
     * The restore is kept in `sync_state` while it runs, and no drain takes the outbox rows written meanwhile, as each
     * would be recorded as an edit made when it was written; a process that stops before they are recorded records
     * them once it starts again ([finishInterrupted]). Edits the person makes while a restore runs, which goes on in
     * the background, are among them: nothing tells them apart from the restore's, so they are recorded as made when
     * the backup was, losing only to changes made elsewhere since.
     *
     * Preference edits are not captured while [restore] runs; every person-level preference is compared with this
     * device's copy afterwards instead, since a store's listeners may hear a restore's writes only after it returns
     * and would record them as edits made then.
     */
    suspend fun restoreOnThisDevice(
        backupCreatedAt: Long,
        bringBackRemoved: Boolean,
        restore: suspend () -> Unit,
    ): Int {
        val state = handler.await { sync_stateQueries.get().awaitAsOne() }
        if (!state.enabled || state.device_id == null) {
            restore()
            return 0
        }
        return runs.exclusive {
            // One the last process stopped in, if this runs first, as when the platform runs the restore again
            finishLeftOver()
            capture.flush()
            capture.stop()
            handler.await { sync_stateQueries.startRestore(backupCreatedAt) }
            var leftOut = 0
            try {
                restore()
            } finally {
                capture.start()
                // What a failed or cancelled restore wrote stays, so it is recorded as well
                withContext(NonCancellable) { leftOut = stampRestored(bringBackRemoved) }
            }
            leftOut
        }
    }

    /**
     * Empties what [scope] names and runs [restore], for every device of the account; without sync it only runs
     * [restore], as there is no account to roll back.
     *
     * No sync run goes on meanwhile and no drain takes the rows written, as for [restoreOnThisDevice], so no device
     * sees the account empty. A rollback that fails, is cancelled or was cut off by the process stopping puts the
     * rows back ([RollbackRows.undoLeftOver]) and nothing of it is sent. Preferences the restore wrote by then stay, as edits.
     */
    suspend fun <T> rollBack(scope: RollbackScope, restore: suspend () -> T): T {
        val state = handler.await { sync_stateQueries.get().awaitAsOne() }
        if (!state.enabled || state.device_id == null) return restore()
        return runs.exclusive {
            finishLeftOver()
            capture.flush()
            // The edits made before are read from the rows as the person left them
            do {
                val drained = drain.drain()
            } while (drained > 0)
            handler.await(inTransaction = true) {
                sync_stateQueries.startRestore(backupCreatedAt = null)
                rollback.empty(this, scope)
            }
            try {
                restore().also {
                    capture.flush()
                    val _ = stampRestored()
                }
            } finally {
                withContext(NonCancellable) { rollback.undoLeftOver() }
            }
        }
    }

    /**
     * Records what a restore the last process stopped in had written, as [restoreOnThisDevice] would have, or undoes
     * a rollback it stopped in. Runs at process start, once capture has resumed, as preferences the restore wrote may
     * have reached their stores only.
     */
    suspend fun finishInterrupted() {
        if (restoreLeftOver()) runs.exclusive { finishLeftOver() }
    }

    private suspend fun restoreLeftOver(): Boolean =
        handler.await { sync_stateQueries.get().awaitAsOne().restore_outbox_seq } != null

    private suspend fun finishLeftOver() {
        rollback.undoLeftOver()
        if (!restoreLeftOver()) return
        try {
            val _ = stampRestored()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Logged where it failed; its rows drain as edits made when they were written
        }
    }

    /**
     * Records the outbox rows written since the restore under way started, and every preference, as changed when its
     * backup was made, and ends the restore; those of a rollback count as changed now, and its preferences as the
     * edits capture heard. A restore that fails to be recorded ends too, logged, so its rows don't keep every edit
     * after them from syncing; they drain as edits made when they were written. A rollback is undone instead.
     */
    private suspend fun stampRestored(bringBackRemoved: Boolean = false): Int {
        var titlesLeftOut = 0
        try {
            writing.write { session ->
                val state = sync_stateQueries.get().awaitAsOne()
                val before = state.restore_outbox_seq ?: return@write
                val device = DeviceId(checkNotNull(state.device_id))
                val backupCreatedAt = state.restore_backup_created_at
                val at = backupCreatedAt?.let { HybridTimestamp(it, 0, device) } ?: session.newEdit()
                val stamps = {
                    if (backupCreatedAt == null) {
                        FieldStamps(rewrittenAt = at)
                    } else {
                        FieldStamps().apply { add(FieldStamps.EVERY_FIELD, at) }
                    }
                }
                val removals = RemovedSinceBackup(this, session.newEdit().takeIf { bringBackRemoved })
                val reads = LocalReads(this, device, settings)
                val taken = sync_outboxQueries.after(before).awaitAsList()
                sync_outboxQueries.deleteAfter(before)
                sync_stateQueries.endRestore()
                if (backupCreatedAt == null) rollback.drop()
                val touched = taken.map { Touched(it.kind, LocalRef(it.local_ref)) }.distinct()
                val present = HashSet<String>()
                (if (backupCreatedAt == null) touched else (touched + preferences(this)).distinct())
                    .sortedBy { SyncKinds.rank(it.kind) }
                    .forEach { row ->
                        val kind = SyncKinds.named(row.kind) ?: return@forEach
                        stampPresent(session, reads, removals, kind, row.ref, stamps())?.let(present::add)
                    }
                // Last: a deleted row's place can be another's by now, whose record has taken the row over
                taken.filter { it.record_key != null && it.record_key !in present }
                    .distinctBy { it.record_key }
                    .sortedByDescending { SyncKinds.rank(it.kind) }
                    .forEach { row ->
                        val kind = SyncKinds.named(row.kind) ?: return@forEach
                        stampAbsent(session, kind, checkNotNull(row.record_key), stamps())
                    }
                titlesLeftOut = removals.titlesLeftOut
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logcat(LogPriority.ERROR, e) { "Couldn't record a restore" }
            if (!rollback.isLeftOver()) handler.await { sync_stateQueries.endRestore() }
            throw e
        }
        return titlesLeftOut
    }

    /** Every preference this device holds that can sync, as the records they are. */
    private suspend fun preferences(database: Database): List<Touched> {
        val profiles = database.sync_local_rowsQueries.profiles().awaitAsList()
        return buildList {
            settings.sharedKeys().forEach { key -> SharedSettings.of(key)?.let { add(Touched(it.name, it.ref(key))) } }
            profiles.forEach { profile ->
                settings.profileKeys(profile._id).forEach { key ->
                    ProfileSettings.of(key)?.let { add(Touched(it.name, it.ref(profile._id, key))) }
                }
                settings.sourceKeys(profile._id).forEach { (sourceId, keys) ->
                    keys.forEach {
                        add(Touched(SourceSettingKind.name, SourceSettingKind.ref(profile._id, sourceId, it)))
                    }
                }
            }
        }
    }

    /** Records the row at [ref] as [stamps] says, and returns the key of the record it holds, if it holds one. */
    private suspend fun <P : Any> Database.stampPresent(
        session: ApplySession,
        reads: LocalReads,
        removals: RemovedSinceBackup,
        kind: SyncedKind<P>,
        ref: LocalRef,
        stamps: FieldStamps,
    ): String? {
        val read = kind.read(reads, ref) as? LocalRead.Found ?: return null
        val stored = sync_recordsQueries.getByKey(read.key).awaitAsOneOrNull()
        val payload = removals.payload(kind, ref, read, stored?.let { RecordState.of(it.deleted, it.payload) }, stamps)
        val restored = kind.encode(payload, stored?.payload)
        session.restored(kind, read.key, ref.json, RecordState.Live(restored))
        return read.key
    }

    /** Records the row the record [key] held, which the restore deleted, as gone. */
    private suspend fun <P : Any> Database.stampAbsent(
        session: ApplySession,
        kind: SyncedKind<P>,
        key: String,
        stamps: FieldStamps,
    ) {
        val stored = sync_recordsQueries.getByKey(key).awaitAsOneOrNull()?.takeUnless { it.deleted } ?: return
        val removed = when (kind.absence) {
            SyncedKind.Absence.TOMBSTONE ->
                RecordState.Deleted(Tombstone(checkNotNull(stamps.latest), last = stored.payload))
            SyncedKind.Absence.REMOVED_FLAG ->
                RecordState.Live(kind.encode(kind.withoutRow(kind.decode(stored.payload), stamps), stored.payload))
            SyncedKind.Absence.KEEP -> return
        }
        session.restored(kind, key, localRef = null, removed)
    }

    /** A row or preference the restore may have written. */
    private data class Touched(val kind: String, val ref: LocalRef)
}
