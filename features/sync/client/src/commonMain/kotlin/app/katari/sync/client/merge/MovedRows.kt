package app.katari.sync.client.merge

import app.katari.sync.client.record.SyncedKind
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.Tombstone
import app.katari.sync.records.payload.newestEdit

/**
 * How a record's row came to the key it has now, for a kind whose rows move between keys ([SyncedKind.moveInto]): after
 * how many [moves], counted since versions that count them, and the key of the record it was kept under before the last.
 */
internal class RowPlace(val moves: Int, val movedFrom: String?)

/**
 * The deletion of the record that held [last], whose row moved to the key [replacedBy]. It is dated by the last edit it
 * takes along rather than by the move, so that the record a row moving back brings back ([returned]) is dated just after
 * that edit, and still loses to what was read elsewhere meanwhile.
 */
internal fun <P : Any> SyncedKind<P>.movedTo(replacedBy: String, last: ByteArray) = Tombstone(
    deletedAt = newestEdit(serializer, decode(last)) ?: Stamped.UNKNOWN_EDIT,
    replacedBy = replacedBy,
    last = last,
)

/**
 * [payload] of a row that moved back to the key [deletion] deleted its record at, edited after the deletion: versions
 * that don't count moves go by the time alone.
 */
internal fun <P : Any> SyncedKind<P>.returned(payload: P, deletion: Tombstone): P {
    val deletedAt = deletion.deletedAt
    if (newestEdit(serializer, payload).let { it != null && it > deletedAt }) return payload
    return editedAt(payload, deletedAt.copy(counter = deletedAt.counter + 1))
}

/**
 * Whether the row of [payload] moved back to its key after [deletion], which deleted the record there as the row moved
 * away. Otherwise [payload] is from before that move, whatever was edited in it since by a device that hadn't heard.
 */
internal fun <P : Any> SyncedKind<P>.movedBackSince(payload: P, deletion: Tombstone): Boolean {
    val movedTo = deletion.replacedBy ?: return false
    val place = placeOf(payload) ?: return false
    val deleted = placeWhenDeleted(deletion)
    if (place.moves != (deleted?.moves ?: 0)) return place.moves > (deleted?.moves ?: 0)
    return place.movedFrom == movedTo && deleted?.movedFrom != movedTo
}

/** The last move decides, then the time, and the key it moved to where two devices moved a row to different ones. */
internal val <P : Any> SyncedKind<P>.laterDeletion: Comparator<Tombstone>
    get() = compareBy<Tombstone> { placeWhenDeleted(it)?.moves ?: 0 }
        .thenBy { it.deletedAt }
        .thenBy { it.replacedBy.orEmpty() }

private fun <P : Any> SyncedKind<P>.placeWhenDeleted(deletion: Tombstone): RowPlace? =
    deletion.last.takeIf { it.isNotEmpty() }?.let { placeOf(decode(it)) }
