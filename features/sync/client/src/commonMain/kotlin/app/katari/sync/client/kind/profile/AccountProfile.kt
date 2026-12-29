package app.katari.sync.client.kind.profile

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.protocol.record.SequencedRecord
import app.katari.sync.records.library.ProfilePayload
import kotlinx.serialization.protobuf.ProtoBuf
import tachiyomi.data.Database

/**
 * The account's copy of the profile [uuid] as this device last heard of it: the one held while the profile is off here,
 * or else the one stored. Null when the account has none, as for a profile only this device has or one deleted on
 * another.
 */
internal suspend fun Database.accountProfile(uuid: String): ProfilePayload? {
    val key = ProfileKind.key(uuid)
    val held = sync_pendingQueries.get(key).awaitAsOneOrNull()
        ?.let { ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), it.record).record }
        ?.takeIf { ProfileKind.reads(it.kindVersion) }
    if (held != null) return if (held.deleted) null else ProfileKind.decode(held.payload)
    return sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
        ?.takeIf { it.synced && !it.deleted }
        ?.let { ProfileKind.decode(it.payload) }
}
