package app.katari.sync.protocol.pull

import app.katari.sync.protocol.record.SequencedRecord
import app.katari.sync.protocol.server.ServerIdentity
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * A page of records in sequence order. The device commits each page with the position it moves the device to, so a
 * pull interrupted anywhere resumes after the last page committed.
 */
@Serializable
data class PullPage(
    @ProtoNumber(1) val records: List<SequencedRecord> = emptyList(),
    /** The [PullRequest.after] of the next page, and the device's position once this page is applied. */
    @ProtoNumber(2) val nextCursor: Long,
    @ProtoNumber(3) val hasMore: Boolean = false,
    @ProtoNumber(4) val server: ServerIdentity,
    /** The account's history chain at [nextCursor] ([ServerIdentity.chain]); the next pull sends it back. */
    @ProtoNumber(5) val nextChain: String = "",
    /** The server takes [PullRequest.syncedUpTo], so the device may ask for the next page while it applies this one. */
    @ProtoNumber(6) val keepsSyncedUpTo: Boolean = false,
    /** The server answers a [KindsRequest]. */
    @ProtoNumber(7) val handsOutKinds: Boolean = false,
)
