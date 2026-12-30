package app.katari.sync.client.part

import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.entry.EntryPayload
import app.katari.sync.client.kind.localtitle.LOCAL_SOURCE_REFERENCE
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.record.RecordOfKind
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.record.SequencedRecord
import kotlinx.serialization.protobuf.ProtoBuf
import tachiyomi.data.Database

/**
 * Whether a record belongs to a part of the account this device chose not to sync: one its kind's choice turns off
 * ([SyncedKind.syncsOn]), a title's own value of a setting that doesn't sync here ([SyncedKind.overriddenSetting],
 * found through [viewerSettings]), one of a local title while the local source doesn't sync, or one in a profile the
 * device doesn't sync. A record of an entry is in the entry's profile and of its source, found from the entry's record,
 * stored or held; one whose entry isn't here at all counts as synced, and waits for its entry as any record does. A
 * record that is a part of another ([SyncedKind.wholeOf]) is of that one's entry.
 *
 * With [ChoiceSet.askBeforeNewProfiles], a profile this device never had is off from its first record on, and [ask]
 * hears of it once, to keep it waiting for the person's answer. A profile [admit]ted is never asked about.
 */
internal class OffParts(
    val choices: ChoiceSet,
    private val database: Database,
    val viewerSettings: ViewerSettingPreferences,
    private val ask: (profileUuid: String) -> Unit = {},
) {
    private val entries = HashMap<String, EntryPayload?>()

    /** The keys of the entries that the records others are a part of name, by those records' keys. */
    private val entryKeysOfWholes = HashMap<String, String>()
    private val asked = HashSet<String>()
    private val known = HashSet<String>()

    /**
     * Takes [profile] as one this device has, as the person said it comes here: its records, which waited for that
     * answer while the device never had it, are taken in rather than asked about again.
     */
    fun admit(profile: String) {
        known += profile
    }

    suspend fun <P : Any> isOff(kind: SyncedKind<P>, payload: P): Boolean {
        if (!kind.syncsOn(choices, payload)) return true
        if (kind.overriddenSetting(payload, viewerSettings)?.let(choices::syncsSetting) == false) return true
        if (!choices.syncs(DataGroup.LOCAL_SOURCE) &&
            entryOf(kind, payload)?.source == LOCAL_SOURCE_REFERENCE
        ) {
            return true
        }
        if (choices.profilesOff.isEmpty() && !choices.askBeforeNewProfiles) return false
        val other = kind.alsoPartOf(payload)?.let { entryKeyOf(it) }?.let { entry(it) }
        return listOfNotNull(profileOf(kind, payload), other?.profileUuid).any { profile ->
            !choices.syncsProfile(profile) || profile in asked || asksAbout(profile)
        }
    }

    /** [isOff] for a record as stored or received; a deletion by the payload it last had, which tells its parts. */
    suspend fun isOff(kind: SyncedKind<*>, deleted: Boolean, bytes: ByteArray): Boolean {
        val payload = lastPayload(RecordState.of(deleted, bytes)) ?: return false
        return decodedIsOff(kind, payload)
    }

    /** [isOff] for the deletion of [key] as received, by this device's own copy where it doesn't hold what it deletes. */
    suspend fun <P : Any> isOff(kind: SyncedKind<P>, key: String, deletion: RecordState.Deleted): Boolean {
        val payload = lastPayload(deletion)?.let(kind::decode) ?: lastPayloadOf(kind, key) ?: return false
        return isOff(kind, payload)
    }

    /** The profile a record as stored is in, when it is in one. */
    suspend fun profileOf(kind: SyncedKind<*>, deleted: Boolean, bytes: ByteArray): String? {
        val payload = lastPayload(RecordState.of(deleted, bytes)) ?: return null
        return decodedProfileOf(kind, payload)
    }

    private suspend fun <P : Any> decodedIsOff(kind: SyncedKind<P>, bytes: ByteArray) = isOff(kind, kind.decode(bytes))

    private suspend fun <P : Any> decodedProfileOf(kind: SyncedKind<P>, bytes: ByteArray) =
        profileOf(kind, kind.decode(bytes))

    suspend fun <P : Any> profileOf(kind: SyncedKind<P>, payload: P): String? =
        kind.profileOf(payload) ?: entryOf(kind, payload)?.profileUuid

    /** The entry the record belongs to; null for a record of none, or of one that isn't here. */
    private suspend fun <P : Any> entryOf(kind: SyncedKind<P>, payload: P): EntryPayload? {
        val entryKey = kind.entryKeyOf(payload) ?: kind.wholeOf(payload)?.let { entryKeyOf(it) }
        return entryKey?.let { entry(it) }
    }

    private suspend fun <P : Any> entryKeyOf(whole: RecordOfKind<P>): String? = when {
        whole.kind === EntryKind -> whole.key
        else -> entryKeysOfWholes[whole.key]
            ?: lastPayloadOf(whole.kind, whole.key)?.let(whole.kind::entryKeyOf)
                ?.also { entryKeysOfWholes[whole.key] = it }
    }

    private suspend fun asksAbout(profile: String): Boolean {
        if (!choices.askBeforeNewProfiles || profile == ProfileKind.DEFAULT_UUID || profile in known) return false
        val isNew = database.sync_applyQueries.profileId(profile).awaitAsOneOrNull() == null &&
            database.sync_recordsQueries.getByKey(ProfileKind.key(profile)).awaitAsOneOrNull() == null
        if (isNew) {
            asked += profile
            ask(profile)
        } else {
            known += profile
        }
        return isNew
    }

    private suspend fun entry(entryKey: String): EntryPayload? {
        if (entryKey in entries) return entries[entryKey]
        return lastPayloadOf(EntryKind, entryKey).also { entries[entryKey] = it }
    }

    /** What the record [key], one of [kind], says or last said, stored or held; null where it isn't here. */
    private suspend fun <P : Any> lastPayloadOf(kind: SyncedKind<P>, key: String): P? {
        val stored = database.sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
        val state = if (stored != null) {
            RecordState.of(stored.deleted, stored.payload)
        } else {
            database.sync_pendingQueries.get(key).awaitAsOneOrNull()
                ?.let { ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), it.record).record }
                ?.takeIf { it.kind == kind.name && kind.reads(it.kindVersion) }
                ?.let { RecordState.of(it.deleted, it.payload) }
        }
        return state?.let(::lastPayload)?.let(kind::decode)
    }

    private fun lastPayload(state: RecordState): ByteArray? = when (state) {
        is RecordState.Live -> state.bytes
        is RecordState.Deleted -> state.tombstone.last.takeIf { it.isNotEmpty() }
    }
}
