package app.katari.sync.client.kind.profile

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.merge.RecordState

/**
 * Brings the profile [uuid] back on this device after it was deleted here, as it was when deleted and with everything
 * this device still stores of it: a profile deleted on one device and changed on another stays until the question
 * about it is answered.
 */
internal suspend fun restoreDeletedProfile(writes: LocalWrites, uuid: String) {
    if (writes.database.sync_applyQueries.profileId(uuid).awaitAsOneOrNull() != null) return
    val key = ProfileKind.key(uuid)
    val stored = writes.database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull() ?: return
    val last = when (val state = RecordState.of(stored.deleted, stored.payload)) {
        is RecordState.Deleted -> state.tombstone.last.takeIf { it.isNotEmpty() } ?: return
        is RecordState.Live -> state.bytes
    }
    val _ = ProfileKind.apply(writes, key, ProfileKind.decode(last))
    writes.database.sync_recordsQueries.setLocalRef(localRef = ProfileKind.ref(uuid).json, recordKey = key)
    writes.reapplyProfile(uuid)
}
