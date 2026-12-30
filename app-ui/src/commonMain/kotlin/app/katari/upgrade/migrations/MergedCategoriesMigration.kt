package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

/**
 * Sync used to leave the titles of two categories merged by name recorded under the one that went, so a device that
 * joined the account later put them in the Default category.
 */
class MergedCategoriesMigration : Migration {
    override val name = "merged_categories"

    override suspend fun invoke(graph: MigrationGraph) = graph.mergedCategoryRepair.repair()
}
