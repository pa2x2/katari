package app.katari.sync.client.kind.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.cash.sqldelight.async.coroutines.awaitAsOne
import app.katari.sync.client.apply.ApplyOutcome
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.apply.Standing
import app.katari.sync.client.apply.SyncWriting
import app.katari.sync.client.apply.standing
import app.katari.sync.client.connection.SyncStage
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
 * Records the links and update rules of categories merged by an earlier version, which left them under the key of the
 * one that went, once after an update. A device in the middle of a first sync or a resync does it as they arrive.
 */
@Inject
class MergedCategoryRepair(private val handler: DatabaseHandler, private val writing: SyncWriting) {
    suspend fun repair() {
        val state = handler.await { sync_stateQueries.get().awaitAsOne() }
        if (!state.enabled || state.device_id == null || SyncStage.of(state.stage) != SyncStage.READY) return
        writing.write { session -> session.followMergedCategories() }
    }
}
