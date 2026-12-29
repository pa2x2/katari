package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

/**
 * Switching off the sync of a profile used to delete it here, and switching it on again brought it back without its
 * merges, or without most of its titles when that was cut off. The records still know both.
 */
class SwitchedProfilesMigration : Migration {
    override val name = "switched_profiles"

    override suspend fun invoke(graph: MigrationGraph) {
        graph.mergeRepair.repair()
        graph.profileArrivals.noteIncomplete()
    }
}
