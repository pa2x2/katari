package app.katari.sync.client.firstsync

import app.cash.sqldelight.async.coroutines.await
import app.cash.sqldelight.db.SqlDriver
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.kind.replacement.EntryReplacementKind
import app.katari.sync.client.outbox.OutboxDrain
import dev.zacsweers.metro.Inject
import tachiyomi.data.DatabaseHandler

/**
 * Records the rows a device held before it joined an account (step 3 of [FirstSync]): every row a kind's insert
 * trigger would have captured, had sync been on when it was written, goes into the outbox the way the trigger writes
 * it, but touching no field ([app.katari.sync.client.record.FieldStamps]). The drain then stores each as a record
 * whose fields carry no edit time ([app.katari.sync.records.payload.Stamped.UNKNOWN_EDIT]): it fills in what the
 * account lacks and gives way to every edit made anywhere, which is how values from before sync merge. Reading
 * positions are the exception, as their rows keep when they were read
 * ([app.katari.sync.client.record.FieldStamps.positionEditedAt]).
 *
 * Entry replacements are left out. They are events of a migration made here before sync, whose old entry is gone
 * from this device; replayed on another device they would migrate entries the person kept there.
 *
 * Recording twice is harmless, as the drain finds the second time unchanged, so an interrupted step runs again whole.
 * A device returning to its account with the records of its earlier connection ([recordKept]) finds most rows
 * unchanged that way, keeping what it synced, such as each device's share of the time read (D066).
 */
@Inject
class ExistingRows(
    private val driver: SqlDriver,
    private val handler: DatabaseHandler,
    private val drain: OutboxDrain,
) {
    /** Records every row, reporting to [progress] how many of them are recorded. */
    suspend fun record(progress: (done: Long, total: Long) -> Unit) {
        insert()
        drainAll(replacing = false, progress)
    }

    /**
     * As [record], for a device that kept its records: those whose row now has another key, as every row of a profile
     * paired by name with another identity does, are removed, so the row is recorded as new ([OutboxDrain.drain]).
     */
    suspend fun recordKept(progress: (done: Long, total: Long) -> Unit) {
        insert()
        drainAll(replacing = true, progress)
    }

    /**
     * Puts the rows no record holds in the outbox as [record] does, for the next drain: those of a part of the data
     * that could not sync when they were written.
     */
    suspend fun queueUnrecorded() {
        unrecordedStatements.forEach { driver.execute(null, it, 0).await() }
    }

    private suspend fun insert() {
        statements.forEach { driver.execute(null, it, 0).await() }
    }

    private suspend fun drainAll(replacing: Boolean, progress: (done: Long, total: Long) -> Unit) {
        val total = handler.awaitOne { sync_outboxQueries.count() }
        var done = 0L
        do {
            val drained = drain.drain(replacing = replacing)
            done += drained
            progress(done, total)
        } while (drained > 0)
    }

    private companion object {
        val statements: List<String> = insertStatements(onlyUnrecorded = false)
        val unrecordedStatements: List<String> = insertStatements(onlyUnrecorded = true)

        fun insertStatements(onlyUnrecorded: Boolean): List<String> = SyncKinds.all
            .filter { it != EntryReplacementKind }
            .flatMap { kind ->
                kind.capture.filter { it.event == CaptureTrigger.Event.INSERT }
                    .map { insertStatement(kind.name, it, onlyUnrecorded) }
            }

        // The trigger's own expressions over NEW, with the table read under that name.
        fun insertStatement(kind: String, trigger: CaptureTrigger, onlyUnrecorded: Boolean): String {
            val localRef = "json_array(${trigger.ref.joinToString()})"
            val condition = trigger.condition?.let { " AND ($it)" }.orEmpty()
            val unrecorded = if (onlyUnrecorded) {
                " AND NOT EXISTS (SELECT 1 FROM sync_records WHERE kind = '$kind' AND local_ref = $localRef)"
            } else {
                ""
            }
            return """
                INSERT INTO sync_outbox(kind, local_ref, fields, record_key, changed_at, seen_physical, seen_counter)
                SELECT '$kind', $localRef, 0, NULL, 0, C.seen_physical, C.seen_counter
                FROM main.${trigger.table} AS NEW, sync_clock AS C
                WHERE C.id = 0$condition$unrecorded
            """.trimIndent()
        }
    }
}
