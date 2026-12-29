package app.katari.sync.protocol.pull

import app.katari.sync.protocol.record.SequencedRecord
import app.katari.sync.protocol.server.ServerIdentity
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * Asks for the live records of [kinds], oldest first, so a device taking the whole account has what the person looks at
 * first, such as the library's titles and categories, before the many records that make up the rest. Like a
 * [GroupRequest] it moves no position, and the pull brings the same records again.
 *
 * A device asks only once a pull from the start answered ([PullPage.handsOutKinds]): the server keeps the deletions made
 * after that for it, so one of a record handed out here still reaches it.
 */
@Serializable
data class KindsRequest(
    @ProtoNumber(1) val kinds: List<String>,
    /** The sequence of the last record handed out so far; 0 asks for the first page. */
    @ProtoNumber(2) val after: Long = 0,
)

/** A page of the records asked for, in sequence order. The next one is asked for from the last one's sequence. */
@Serializable
data class KindsPage(
    @ProtoNumber(1) val records: List<SequencedRecord> = emptyList(),
    @ProtoNumber(2) val hasMore: Boolean = false,
    @ProtoNumber(3) val server: ServerIdentity,
)
