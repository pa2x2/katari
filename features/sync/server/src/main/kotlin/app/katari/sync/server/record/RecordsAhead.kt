package app.katari.sync.server.record

import app.katari.sync.protocol.pull.GroupRecords
import app.katari.sync.protocol.pull.GroupRequest
import app.katari.sync.protocol.pull.KindsPage
import app.katari.sync.protocol.pull.KindsRequest
import app.katari.sync.server.storage.ServerStorage

/**
 * Hands out records ahead of a device's position: one group's, or an account's of a few kinds. Unlike a pull it records
 * no position, since the device has not seen what comes before them.
 */
class RecordsAhead(private val storage: ServerStorage, private val pageSize: Int) {
    fun group(accountId: Long, request: GroupRequest, protocolVersion: Int): GroupRecords = storage.read {
        GroupRecords(
            records = storage.records.group(accountId, request.group, request.after, MAX_GROUP_RECORDS)
                .map { it.readableAt(protocolVersion) },
            server = storage.identityOf(accountId),
        )
    }

    fun kinds(accountId: Long, request: KindsRequest, protocolVersion: Int): KindsPage = storage.read {
        val found = storage.records.liveOfKinds(accountId, request.kinds, request.after, limit = pageSize + 1)
        KindsPage(
            records = found.take(pageSize).map { it.readableAt(protocolVersion) },
            hasMore = found.size > pageSize,
            server = storage.identityOf(accountId),
        )
    }

    private companion object {
        // An entry's records: itself, its read or bookmarked chapters, their progress and history. A group past this
        // is not one a person is about to look at, and the pull that follows brings the rest.
        const val MAX_GROUP_RECORDS = 10_000
    }
}
