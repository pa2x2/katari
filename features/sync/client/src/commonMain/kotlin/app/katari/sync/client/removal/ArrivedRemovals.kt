package app.katari.sync.client.removal

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplySession
import app.katari.sync.client.apply.HoldReason
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.kind.entry.EntryKind
import app.katari.sync.client.kind.merge.MergeMemberKind
import app.katari.sync.client.kind.profile.ProfileKind
import app.katari.sync.client.kind.replacement.replacementOf
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.question.Question
import app.katari.sync.client.record.LocalRef
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.record.SequencedRecord
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromByteArray
import kotlinx.serialization.protobuf.ProtoBuf
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler
import tachiyomi.data.subscribeToList

/**
 * Keeps what another device did from emptying this one unasked. Whatever arrives that would take a title out of the
 * library here or delete a profile is held ([HoldReason.REMOVAL]) until its run has taken in everything new, and then
 * counted ([settle]): a few titles go as any change does, while many, or a profile with titles in it, stay here until
 * the person says whether they go ([Question.LargeRemoval]). What leaves a merge is held with them, since a title taken out of
 * the library leaves its merge too, and keeping it brings that back.
 */
@Inject
class ArrivedRemovals(
    private val handler: DatabaseHandler,
    private val writing: SyncWriting,
) {
    /** Applies the removals held that are few, and asks about the rest. */
    suspend fun settle() {
        if (!handler.await { sync_pendingQueries.hasHeldFor(REASONS).awaitAsOne() }) return
        writing.writeHoldingFailures { session ->
            val held = heldRemovals()
            val asked = held.large(librarySize())
            asked.flatMap { it.records }.forEach { record ->
                sync_pendingQueries.setReason(HoldReason.REMOVAL_ASKED.stored, record.record.key)
            }
            val kept = asked.flatMapTo(HashSet()) { removal -> removal.records.map { it.record.key } }
            held.records.filterNot { it.record.key in kept }.forEach { session.receiveRemoval(it) }
        }
    }

    /** The removals waiting for the person's answer. */
    internal fun asked(): Flow<List<HeldRemoval>> = handler
        .subscribeToList { sync_pendingQueries.heldFor(listOf(HoldReason.REMOVAL_ASKED.stored)) }
        .map { rows -> if (rows.isEmpty()) emptyList() else handler.await { removals(rows.map(::decode)).all() } }

    /** Lets the removal of the profile [profileUuid], or of titles where null, go ahead here. */
    internal suspend fun removeHere(profileUuid: String?): Unit = writing.writeHoldingFailures { session ->
        asked(profileUuid).forEach { session.receiveRemoval(it) }
    }

    /** Undoes that removal on every device: what it took away is kept as an edit made now. */
    internal suspend fun keep(profileUuid: String?): Unit = writing.write { session ->
        asked(profileUuid).forEach { session.keepRemoved(it) }
    }

    private suspend fun Database.asked(profileUuid: String?): List<SequencedRecord> =
        removals(sync_pendingQueries.heldFor(listOf(HoldReason.REMOVAL_ASKED.stored)).awaitAsList().map(::decode))
            .all().firstOrNull { it.profileUuid == profileUuid }?.records.orEmpty()

    private suspend fun Database.heldRemovals() =
        removals(sync_pendingQueries.heldFor(REASONS).awaitAsList().map(::decode))

    /** [records] by what they take away here, less what isn't here any more or was only replaced by another title. */
    private suspend fun Database.removals(records: List<SequencedRecord>): Removals {
        val sizes = sync_first_syncQueries.librarySizes().awaitAsList().associate { it.profile_id to it.size.toInt() }
        val profiles = ArrayList<HeldRemoval>()
        val titles = LinkedHashMap<String, SequencedRecord>()
        val merges = HashMap<String, SequencedRecord>()
        records.forEach { record ->
            val key = record.record.key
            val here = sync_recordsQueries.getByKey(key).awaitAsOneOrNull()
                ?.takeIf { !it.deleted && it.local_ref != null }
                ?: return@forEach
            when (record.record.kind) {
                ProfileKind.name -> {
                    val uuid = LocalRef(here.local_ref!!).text(0)
                    val id = sync_applyQueries.profileId(uuid).awaitAsOneOrNull() ?: return@forEach
                    profiles += HeldRemoval(uuid, listOf(record), sizes[id] ?: 0, deletedAt(record))
                }
                EntryKind.name -> {
                    val inLibrary = EntryKind.decode(here.payload).favorite.value
                    if (inLibrary && replacementOf(key) == null) titles[key] = record
                }
                MergeMemberKind.name -> merges[MergeMemberKind.decode(here.payload).memberKey] = record
            }
        }
        val library = titles.values.maxOfOrNull { EntryKind.decode(it.record.payload).favorite.at }?.let { latest ->
            HeldRemoval(
                profileUuid = null,
                records = titles.values + titles.keys.mapNotNull(merges::get),
                titles = titles.size,
                removedAt = latest,
            )
        }
        return Removals(records, profiles, library)
    }

    private suspend fun Database.librarySize(): Int =
        sync_first_syncQueries.librarySizes().awaitAsList().sumOf { it.size }.toInt()

    private class Removals(
        val records: List<SequencedRecord>,
        private val profiles: List<HeldRemoval>,
        private val titles: HeldRemoval?,
    ) {
        fun all(): List<HeldRemoval> = profiles + listOfNotNull(titles)

        fun large(librarySize: Int): List<HeldRemoval> = profiles.filter { it.titles >= FEW } +
            listOfNotNull(
                titles?.takeIf {
                    it.titles >= FEW && (it.titles >= MANY || it.titles * SHARE >= librarySize)
                },
            )
    }

    private companion object {
        val REASONS = listOf(HoldReason.REMOVAL.stored, HoldReason.REMOVAL_ASKED.stored)

        /** Titles fewer than this go without asking, whatever part of the library they are. */
        const val FEW = 10

        /** Titles that are asked about in a library of any size. */
        const val MANY = 100

        /** The part of the library, one in this many, that makes fewer titles than [MANY] asked about. */
        const val SHARE = 10

        fun deletedAt(record: SequencedRecord): HybridTimestamp =
            (RecordState.of(record.record.deleted, record.record.payload) as RecordState.Deleted).tombstone.deletedAt

        fun decode(record: ByteArray): SequencedRecord =
            ProtoBuf.decodeFromByteArray(SequencedRecord.serializer(), record)
    }
}

/**
 * [titles] titles another device took out of the library, or the profile [profileUuid] with that many in it, still here
 * until the person says whether they go. [records] are what arrived of it, the last made at [removedAt].
 */
internal class HeldRemoval(
    val profileUuid: String?,
    val records: List<SequencedRecord>,
    val titles: Int,
    val removedAt: HybridTimestamp,
)
