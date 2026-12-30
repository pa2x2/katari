package app.katari.sync.client.kind.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.apply.LocalWrites
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.records.payload.Stamped

/**
 * Puts the titles back in the categories [deletedAt] names by key, which this device deleted at those times and has
 * again ([SyncedKind.deletionTakesData]). Deleting a category takes its titles out of it, in the same write, so that
 * time tells them from titles the person had taken out before.
 */
internal suspend fun LocalWrites.returnTitles(deletedAt: Map<String, HybridTimestamp>) {
    database.sync_recordsQueries.kindPageAfter(CategoryMembershipKind.name, 0, Long.MAX_VALUE).awaitAsList()
        .filterNot { it.deleted }
        .forEach { record ->
            val link = CategoryMembershipKind.decode(record.payload)
            val takenOut = link.removed.at
            val deletion = deletedAt[link.categoryKey]
            if (!link.removed.value || takenOut.physicalMillis != deletion?.physicalMillis) return@forEach
            val returned = Stamped(false, takenOut.copy(counter = takenOut.counter + 1))
            change(CategoryMembershipKind, record.record_key, link.copy(removed = returned))
        }
}
