package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

/** Sync used to lose titles of the merges other devices made; their records still know them. */
class MergeRepairMigration : Migration {
    override val name = "merge_repair"
    override val version = 129

    override suspend fun invoke(graph: MigrationGraph) {
        graph.mergeRepair.repair()
    }
}
