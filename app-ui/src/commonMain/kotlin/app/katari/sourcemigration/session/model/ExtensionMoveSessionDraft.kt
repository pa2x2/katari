package app.katari.sourcemigration.session.model

import app.katari.entry.interactions.migration.EntryMigrationOperationKey
import app.katari.entry.interactions.migration.EntryMigrationOption
import tachiyomi.domain.entry.model.Entry

/** A session an extension starts to move [moves], which run in their order without a review. */
data class ExtensionMoveSessionDraft(
    val profileId: Long,
    val extensionName: String,
    val moves: List<ExtensionMoveDraft>,
) {
    init {
        require(moves.isNotEmpty()) { "An extension move session requires at least one move" }
    }
}

data class ExtensionMoveDraft(
    val source: Entry,
    val target: Entry,
    val operationKey: EntryMigrationOperationKey,
    val options: Set<EntryMigrationOption>,
    val joinsSeries: Boolean,
    /** Why the move can't run, which the session then only records; null for one that can. */
    val rejection: String?,
)
