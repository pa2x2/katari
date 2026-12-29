package app.katari.sync.client.record

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.capture.CaptureTrigger
import app.katari.sync.client.merge.RowPlace
import app.katari.sync.client.part.ChoiceSet
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.part.ViewerSettingPreferences
import app.katari.sync.client.setting.read.LocalPreference
import app.katari.sync.client.setting.scope.PreferenceScopes
import app.katari.sync.client.setting.scope.SettingsArea
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.file.FileReference
import app.katari.sync.records.RecordFormat
import app.katari.sync.records.payload.newestEdit
import kotlinx.serialization.KSerializer

/**
 * One kind of synced record: its name and format version as the envelope carries them, its payload, which writes
 * capture it, and how a local row becomes its payload.
 *
 * A record of a version older apps can't read is held there without being applied. The records this device stored under
 * an older version it still reads are read again from their rows ([app.katari.sync.client.outbox.OutboxDrain]), so what
 * the new version keeps or reads differently reaches the server.
 */
abstract class SyncedKind<P : Any>(
    name: String,
    version: Int,
    serializer: KSerializer<P>,
    /** What a record becomes once its local row is gone. */
    val absence: Absence,
    oldestReadableVersion: Int = version,
    groupOf: (P) -> String? = { null },
) : RecordFormat<P>(name, version, serializer, oldestReadableVersion, groupOf) {
    /** For a kind the server reads as well. */
    constructor(
        format: RecordFormat<P>,
        absence: Absence,
    ) : this(format.name, format.version, format.serializer, absence, format.oldestReadableVersion, format.groupOf)

    internal abstract val capture: List<CaptureTrigger>

    internal abstract suspend fun read(reads: LocalReads, ref: LocalRef): LocalRead<P>

    /**
     * The key of the record the row [ref] makes now, null when it makes none: always the one [read] finds, for a kind
     * that knows it without reading what the record would hold.
     */
    internal open suspend fun key(
        reads: LocalReads,
        ref: LocalRef,
    ): String? = (read(reads, ref) as? LocalRead.Found)?.key

    /**
     * Writes to the row [ref] locates what its record holds and the row lost, when the row was deleted with its owner,
     * which leaves its record ([CaptureTrigger.owners]), and made again since. The drain does it before it first reads
     * a row it drains an edit of, so the edit adds to the record rather than starting it over. A restore doesn't: the
     * rows it writes hold the backup's values whole.
     */
    internal open suspend fun rejoin(reads: LocalReads, ref: LocalRef) = Unit

    /**
     * Whether the deleted row [ref] went as part of deleting its owner although the app deleted it first, while the
     * owner was still there for the capture to see ([CaptureTrigger.owners]). Its record then stays as it is.
     */
    internal open suspend fun wentWithOwner(reads: LocalReads, ref: LocalRef): Boolean = false

    /**
     * The payload holding both [local]'s and [incoming]'s edits of one record (D017). Every device must reach the same
     * payload from the same edits whatever order they come in, so it is commutative, associative and idempotent. The
     * fields a key is computed from are equal in both.
     */
    internal abstract fun merge(local: P, incoming: P): P

    /** When the edit was made that keeps a record holding [payload] from a deletion elsewhere before it. */
    internal open fun keptBy(payload: P): HybridTimestamp? = newestEdit(serializer, payload)

    /**
     * Writes [payload], the record [key] as merged with another device's copy, to this device's rows: inserting the
     * row when it isn't here, updating the synced columns when it is. Only sync writes this way, never capturing it
     * as an edit ([app.katari.sync.client.apply.IncomingRecords]).
     */
    internal abstract suspend fun apply(writes: LocalWrites, key: String, payload: P): ApplyOutcome

    /**
     * Removes the row [ref] locates, null when none here holds the record [key] another device deleted. Only kinds
     * whose records are deleted ([Absence.TOMBSTONE]) remove anything.
     */
    internal open suspend fun applyDeletion(writes: LocalWrites, key: String, ref: LocalRef?): ApplyOutcome =
        ApplyOutcome.Applied(null)

    /**
     * [edits], made to a record before another device deleted it in favour of [replacement]
     * ([app.katari.sync.records.payload.Tombstone.replacedBy]) as its row moved to that one's key, as edits of that one,
     * with the fields its key is computed from. Null for a kind whose records are only ever replaced by merging into
     * another row, whose edits go with the deletion.
     */
    internal open val moveInto: ((edits: P, replacement: P) -> P)? = null

    /** How the row of [payload] came to its key, for a kind that has [moveInto]. */
    internal open fun placeOf(payload: P): RowPlace? = null

    /**
     * [payload] with its newest edit made at [at], for a kind that has [moveInto]
     * ([app.katari.sync.client.merge.returned]).
     */
    internal open fun editedAt(payload: P, at: HybridTimestamp): P = payload

    /**
     * The live record that holds the row [ref] under a key other than [key], the row's now: the record the row was
     * synced as before a change of what its key is computed from moved it, with its payload as stored.
     */
    internal suspend fun heldBeforeMove(reads: LocalReads, ref: LocalRef, key: String): HeldRecord<P>? {
        val held = reads.database.sync_recordsQueries.getByLocalRef(name, ref.json).awaitAsOneOrNull()
        if (held == null || held.deleted || held.record_key == key) return null
        return HeldRecord(held.record_key, decode(held.payload))
    }

    /** The entry a record of this kind belongs to, so records of an entry another one replaced follow it there. */
    internal open fun entryKeyOf(payload: P): String? = null

    /**
     * The record [payload] is a part of, for a kind that names that rather than the entry both belong to, or the entry
     * itself, for a kind whose records stay with it when another entry replaces it; null for any other. Without it such
     * a record would sync whatever this device chose for its entry's part of the account.
     */
    internal open fun wholeOf(payload: P): RecordOfKind<*>? = null

    /**
     * Another record [payload] is as much a part of as of [wholeOf], such as where a replacement leads: it syncs only
     * where both do, as one of them without the other leaves the entry in neither place.
     */
    internal open fun alsoPartOf(payload: P): RecordOfKind<*>? = null

    /** The data group whose switch this kind follows; null for one that always syncs, or follows something else. */
    internal open val dataGroup: DataGroup? = null

    /** Whether this device syncs [payload] by what it chose ([ChoiceSet]), its profile aside. */
    internal open fun syncsOn(choices: ChoiceSet, payload: P): Boolean = dataGroup?.let(choices::syncs) ?: true

    /**
     * The key of the app setting a record of this kind holds a title's own value of, whose sync choice it follows
     * besides [syncsOn]; null for a record that stands in for no setting.
     */
    internal open fun overriddenSetting(payload: P, viewerSettings: ViewerSettingPreferences): String? = null

    /** The uuid of the profile a record of this kind is in, when its payload names one rather than an entry. */
    internal open fun profileOf(payload: P): String? = null

    /** The key of the app preference a setting record holds; null for a record that holds none. */
    internal open fun settingKey(payload: P): String? = null

    /** The preference the row [ref] locates, for a kind whose rows are app preferences; null for any other. */
    internal open fun localPreference(ref: LocalRef): LocalPreference? = null

    /** The Settings area of a setting record; null for a record that is no setting. */
    internal open fun settingsArea(payload: P): SettingsArea? = settingKey(payload)?.let(PreferenceScopes::markOf)?.area

    /**
     * The files a payload names, which the envelope lists so the server keeps them while the record is live
     * ([app.katari.sync.protocol.record.RecordEnvelope.files]); null for a kind whose records name none, whose payloads
     * a push then doesn't decode.
     */
    internal open val files: ((P) -> List<FileReference>)? = null

    /** When the file [payload] names was set, for a kind with a file of its own ([files]). */
    internal open fun fileSetAt(payload: P): HybridTimestamp? = null

    /**
     * Whether deleting a row takes something the person had, such as a category, rather than setting a choice back to
     * none. What this device deletes of such a kind while it doesn't sync it is kept in the account, and comes back
     * once it syncs the kind again.
     */
    internal open val deletionTakesData: Boolean = false

    /**
     * [previous] once its row is gone, for a record that isn't deleted with it: marked removed for
     * [Absence.REMOVED_FLAG], and for [Absence.KEEP] with what [stamps] tell of edits the row took with it.
     */
    internal open fun withoutRow(previous: P, stamps: FieldStamps): P = previous

    /** Whether the person took away what [payload] stands for while its record stays, such as a title's place in the Library. */
    internal open fun isRemoved(payload: P): Boolean = false

    /** [payload] as an edit made at [at], for one a removal would take ([isRemoved]) or a setting to win over others. */
    internal open fun kept(payload: P, at: HybridTimestamp): P = payload

    enum class Absence {
        /** Deleted, as a tombstone envelope. */
        TOMBSTONE,

        /** Kept, with its removed flag set: one record per member of a set, so adding and removing both merge. */
        REMOVED_FLAG,

        /** Kept as last synced: the row went away for a reason that is not the person's intent, like a refresh. */
        KEEP,
    }
}

/** The record [key] as stored, with its [payload]. */
class HeldRecord<P : Any>(val key: String, val payload: P)

/** The record [key], one of [kind]. */
internal class RecordOfKind<P : Any>(val kind: SyncedKind<P>, val key: String)
