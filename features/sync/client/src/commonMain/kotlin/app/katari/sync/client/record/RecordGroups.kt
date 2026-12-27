package app.katari.sync.client.record

import app.katari.sync.client.kind.SyncKinds
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.merge.RecordState
import app.katari.sync.records.RecordKeys
import kotlinx.serialization.SerializationException

/**
 * The group a record travels in ([app.katari.sync.protocol.record.RecordEnvelope.group]), which a device fetches ahead
 * of its position: an entry with everything that belongs to it, so a device picked up after another one has the
 * entry's progress first (D052), and the account's profiles, which a first sync pairs this device's with before
 * taking anything else. The server finds what it shows of a local title by its group. Group names are computed like
 * keys, so the server learns only which records go together.
 */
object RecordGroups {
    val PROFILES: String = RecordKeys.derive("group.profiles")

    fun entry(entryKey: String): String = entryKey

    /** The group of the record [key] of [kind] as [deleted] and [payload] hold it; empty when it is in none. */
    internal fun of(kind: String, key: String, deleted: Boolean, payload: ByteArray): String {
        val synced = SyncKinds.named(kind) ?: return ""
        ownGroup(synced, key)?.let { return it }
        val bytes = when (val state = RecordState.of(deleted, payload)) {
            is RecordState.Live -> state.bytes
            is RecordState.Deleted -> state.tombstone.last.takeIf { it.isNotEmpty() } ?: return ""
        }
        return try {
            decodedOf(synced, key, bytes)
        } catch (_: SerializationException) {
            ""
        } catch (_: IllegalArgumentException) {
            ""
        }
    }

    /** The group of the live record [key] of [kind] whose payload is [payload]; empty when it is in none. */
    internal fun <P : Any> of(kind: SyncedKind<P>, key: String, payload: P): String =
        ownGroup(kind, key) ?: kind.groupOf(payload) ?: kind.entryKeyOf(payload)?.let(::entry).orEmpty()

    /** The group a kind's records are in by their kind alone: profiles, and entries, each its own group. */
    private fun ownGroup(kind: SyncedKind<*>, key: String): String? = when (kind) {
        ProfileKind -> PROFILES
        EntryKind -> entry(key)
        else -> null
    }

    private fun <P : Any> decodedOf(kind: SyncedKind<P>, key: String, bytes: ByteArray): String =
        of(kind, key, kind.decode(bytes))
}
