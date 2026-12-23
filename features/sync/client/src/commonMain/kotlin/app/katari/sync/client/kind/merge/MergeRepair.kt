package app.katari.sync.client.kind.merge

import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.connection.SyncStage
import dev.zacsweers.metro.Inject
import tachiyomi.data.DatabaseHandler

/**
 * Puts merges back as their records say, once after an update from a version that lost members of the merges it
 * received. Their records stayed whole, here and on the server, so nothing is asked of either. A device in the middle
 * of a first sync or a resync needs none of it: the records it is about to receive arrange its merges.
 */
@Inject
class MergeRepair(private val handler: DatabaseHandler, private val writing: SyncWriting) {
    suspend fun repair() {
        val state = handler.await { sync_stateQueries.get().awaitAsOne() }
        if (!state.enabled || state.device_id == null || SyncStage.of(state.stage) != SyncStage.READY) return
        writing.write { session -> session.arrangeMerges() }
    }
}
