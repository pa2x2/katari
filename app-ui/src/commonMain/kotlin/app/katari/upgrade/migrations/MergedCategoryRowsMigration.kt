package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

/**
 * [MergedCategoriesMigration], as it first ran, could lose the update rules of a category merged by name on a device
 * that synced with another one that had run it, and cut its titles off from sync. Runs the repair again, which mends
 * both.
 */
class MergedCategoryRowsMigration : Migration {
    override val name = "merged_category_rows"

    override suspend fun invoke(graph: MigrationGraph) = graph.mergedCategoryRepair.repair()
}
