package app.katari.sync.server.record

import app.katari.sync.protocol.pull.GroupRecords
import app.katari.sync.protocol.pull.GroupRequest
import app.katari.sync.server.storage.ServerStorage

/**
 * Hands out one group's records ahead of a device's position. Unlike a pull it records no position, since the device
 * has not seen what comes before them.
 */
class GroupPull(private val storage: ServerStorage) {
    fun of(accountId: Long, request: GroupRequest, protocolVersion: Int): GroupRecords = storage.read {
        GroupRecords(
            records = storage.records.group(accountId, request.group, request.after, MAX_RECORDS)
                .map { it.readableAt(protocolVersion) },
            server = storage.identityOf(accountId),
        )
    }

    private companion object {
        // An entry's records: itself, its read or bookmarked chapters, their progress and history. A group past this
        // is not one a person is about to look at, and the pull that follows brings the rest.
        const val MAX_RECORDS = 10_000
    }
}
