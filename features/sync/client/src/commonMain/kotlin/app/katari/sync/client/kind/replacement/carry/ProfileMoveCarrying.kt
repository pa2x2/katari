package app.katari.sync.client.kind.replacement.carry

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.SyncStage
import app.katari.sync.client.kind.replacement.EntryReplacementKind
import app.katari.sync.client.kind.replacement.Replacement
import dev.zacsweers.metro.Inject
import tachiyomi.data.DatabaseHandler

/**
 * Records what a title had in the profile it was moved from as the title's in the profile it moved to
 * ([ReplacedEntryEdits.carryAll]). A title's history, positions and choices don't change by moving it, so nothing
 * captures them, and a device that joins later, or never had the old profile, would only find them under the title that
 * was moved away.
 */
@Inject
class ProfileMoveCarrying(private val handler: DatabaseHandler, private val writing: SyncWriting) {

    /**
     * Does so for the titles moved on this device since it last did. Until then the record of a move holds the row it
     * was read from. A move into a profile that doesn't sync waits, as its record does, until the profile syncs.
     */
    suspend fun carryMovesMadeHere() {
        handler.awaitList { sync_recordsQueries.movesMadeHere() }.chunked(MOVES_AT_ONCE).forEach { moves ->
            writing.writeHoldingFailures(arriving = false) { session ->
                moves.forEach { move ->
                    session.replacedEntries.carryAll(EntryReplacementKind.decode(move.payload).from)
                    sync_recordsQueries.setLocalRef(localRef = null, recordKey = move.record_key)
                }
            }
        }
    }

    /**
     * Does so once for every title this account's devices moved with an earlier version, which left it all where it
     * was. A device in the middle of a first sync or a resync does it as they arrive.
     */
    suspend fun repair() {
        val state = handler.await { sync_stateQueries.get().awaitAsOne() }
        if (!state.enabled || state.device_id == null || SyncStage.of(state.stage) != SyncStage.READY) return
        handler.await { sync_recordsQueries.byKind(EntryReplacementKind.name).awaitAsList() }
            .filterNot { it.deleted }
            .map { EntryReplacementKind.decode(it.payload) }
            .filter { it.replacement.value.cause == Replacement.Cause.PROFILE_MOVE }
            .chunked(MOVES_AT_ONCE)
            .forEach { moves ->
                writing.writeHoldingFailures(arriving = false) { session ->
                    moves.forEach { session.replacedEntries.carryAll(it.from) }
                }
            }
    }

    private companion object {
        /** Each title's chapters are looked at, and the write keeps every other one waiting. */
        const val MOVES_AT_ONCE = 20
    }
}
