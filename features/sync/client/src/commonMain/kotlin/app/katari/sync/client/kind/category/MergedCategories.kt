package app.katari.sync.client.kind.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.cash.sqldelight.async.coroutines.awaitAsOneOrNull
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.Standing
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.apply.standing
import app.katari.sync.client.connection.SyncStage
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.Tombstone
import app.katari.sync.records.payload.newestEdit
import dev.zacsweers.metro.Inject
import tachiyomi.data.Database
import tachiyomi.data.DatabaseHandler

/*
 * Two categories of one name become one ([CategoryRows]), and the links and update rules of the one that went are
 * recorded again under the key of the one that stayed. Under the old key only the deletion of its category would lead
 * to the one that stayed, and a device that joins later is never sent that deletion: it would leave the titles in the
 * Default category. Every device records the same, so what they push merges into one.
 */

/** The category that [categoryKey] ended up in; null while it is still its own, or gone for good. */
internal suspend fun Database.categoryMergedInto(categoryKey: String): String? =
    (standing(categoryKey) as? Standing.Live)?.key?.takeIf { it != categoryKey }

/**
 * What becomes of the record holding [payload], of a category that was merged into another, once it is recorded there:
 * deleted, as of its last edit, so one made to it by a device that hadn't heard of the merge is carried over in turn.
 */
internal fun <P : Any> SyncedKind<P>.recordedAnew(payload: P): ApplyOutcome = ApplyOutcome.Superseded(
    Tombstone(newestEdit(serializer, payload) ?: Stamped.UNKNOWN_EDIT, last = encode(payload, previous = null)),
)

/**
 * Records what the record [key], of a category that was merged into another, holds as [payload] under the key [keptKey]
 * of the one that stayed, as [kept].
 */
internal suspend fun <P : Any> SyncedKind<P>.recordUnder(
    keptKey: String,
    kept: P,
    writes: LocalWrites,
    key: String,
    payload: P,
): ApplyOutcome {
    writes.change(this, keptKey, kept)
    val _ = writes.handRowOver(this, from = key, to = keptKey)
    return recordedAnew(payload)
}

/**
 * Gives the row the record [from] holds to the record [to], and writes it as that one has it; false when there is no
 * such row or record. Earlier versions left the row with the record of the category that went while the other was
 * stored already, so neither recording the first anew nor its deletion elsewhere writes the second. Without this the
 * row would go with [from], or stay with no record, and deleting it would then reach no other device.
 */
internal suspend fun LocalWrites.handRowOver(kind: SyncedKind<*>, from: String, to: String): Boolean {
    val records = database.sync_recordsQueries
    val ref = records.getByKey(from).awaitAsOneOrNull()?.local_ref ?: return false
    if (records.getByKey(to).awaitAsOneOrNull() == null) return false
    records.detachLocalRef(kind.name, ref, to)
    records.setLocalRef(localRef = ref, recordKey = to)
    reapply(to)
    return true
}

/** Records anew what still names a category merged into another, once the records written with [cause] are. */
internal fun LocalWrites.followMergedCategories(cause: String) =
    afterRecords(CategoryKind.name, cause) { followMergedCategories() }

private suspend fun LocalWrites.followMergedCategories() {
    val merged = HashMap<String, Boolean>()
    suspend fun <P : Any> follow(kind: SyncedKind<P>, categoryKeyOf: (P) -> String) {
        database.sync_recordsQueries.kindPageAfter(kind.name, 0, Long.MAX_VALUE).awaitAsList()
            .filterNot { it.deleted }
            .filter { record ->
                val categoryKey = categoryKeyOf(kind.decode(record.payload))
                merged.getOrPut(categoryKey) { database.categoryMergedInto(categoryKey) != null }
            }
            .forEach { reapply(it.record_key) }
    }
    follow(CategoryMembershipKind) { it.categoryKey }
    follow(CategoryUpdateRulesKind) { it.categoryKey }
}

/**
 * Takes in the deletion stored as the record [key], of a category merged into another if [keptKeyOf] names the record
 * of the one that stayed: that one takes the row over, and is deleted too when a person's deletion, rather than its
 * being recorded anew, deleted this one later. False when the row, if any, is still this record's.
 */
internal suspend fun <P : Any> SyncedKind<P>.leaveRowToKept(
    writes: LocalWrites,
    key: String,
    keptKeyOf: suspend (P) -> String?,
): Boolean {
    val records = writes.database.sync_recordsQueries
    val stored = records.getByKey(key).awaitAsOneOrNull() ?: return false
    val deletion = (RecordState.of(stored.deleted, stored.payload) as? RecordState.Deleted)?.tombstone ?: return false
    val last = deletion.last.takeIf { it.isNotEmpty() }?.let(::decode) ?: return false
    val keptKey = keptKeyOf(last) ?: return false
    val handedOver = writes.handRowOver(this, from = key, to = keptKey)
    val kept = records.getByKey(keptKey).awaitAsOneOrNull()?.takeUnless { it.deleted } ?: return handedOver
    val lastEdit = listOf(last, decode(kept.payload)).mapNotNull { newestEdit(serializer, it) }.maxOrNull()
    if (deletion.deletedAt > (lastEdit ?: Stamped.UNKNOWN_EDIT)) writes.delete(this, keptKey)
    return handedOver
}

/**
 * Writes again the links and update rules whose records hold no row though what they belong to is here
 * ([handRowOver]). Those of a title or a profile no longer on this device hold none rightly.
 */
private suspend fun LocalWrites.writeUnheldRows() {
    suspend fun hasRow(key: String) = (database.standing(key) as? Standing.Live)?.record?.local_ref != null
    suspend fun <P : Any> write(kind: SyncedKind<P>, ownerKeysOf: (P) -> List<String>) {
        database.sync_recordsQueries.kindPageAfter(kind.name, 0, Long.MAX_VALUE).awaitAsList()
            .filter { !it.deleted && it.local_ref == null }
            .filter { record -> ownerKeysOf(kind.decode(record.payload)).all { hasRow(it) } }
            .forEach { reapply(it.record_key) }
    }
    write(CategoryMembershipKind) { listOf(it.entryKey, it.categoryKey) }
    write(CategoryUpdateRulesKind) { listOf(it.categoryKey) }
}

/**
 * Mends what earlier versions left of categories merged by name, once after an update: links and update rules still
 * under the key of the one that went, and those whose row was lost, or left with no record, as they were recorded anew.
 * A device in the middle of a first sync or a resync does the first as they arrive.
 */
@Inject
class MergedCategoryRepair(private val handler: DatabaseHandler, private val writing: SyncWriting) {
    suspend fun repair() {
        val state = handler.await { sync_stateQueries.get().awaitAsOne() }
        if (!state.enabled || state.device_id == null || SyncStage.of(state.stage) != SyncStage.READY) return
        writing.write { session ->
            session.followMergedCategories()
            session.writeUnheldRows()
        }
    }
}
