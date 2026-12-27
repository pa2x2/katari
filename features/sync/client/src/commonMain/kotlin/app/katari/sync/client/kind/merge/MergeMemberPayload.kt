package app.katari.sync.client.kind.merge

import app.katari.sync.records.payload.Stamped
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * One entry's place in a merge the person made: the group's target entry (the target is a member of its own group)
 * and its position there. An entry belongs to one group at most, so moving it to another group changes [target].
 */
@Serializable
data class MergeMemberPayload(
    @ProtoNumber(1) val memberKey: String,
    @ProtoNumber(2) val target: Stamped<String>,
    @ProtoNumber(3) val position: Stamped<Long>,
    @ProtoNumber(4) val removed: Stamped<Boolean>,
    /**
     * On the target's own record: the title it has swapped its own name, notes and settings with, which splitting the
     * merge swaps back; null while it holds its own. An app that doesn't know this keeps it without swapping anything
     * back.
     */
    @ProtoNumber(5) val swappedWith: Stamped<String?> = Stamped(null, Stamped.UNKNOWN_EDIT),
)
