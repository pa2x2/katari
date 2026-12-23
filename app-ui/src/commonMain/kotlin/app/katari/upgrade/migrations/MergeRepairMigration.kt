package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationContext

/** Sync used to lose titles of the merges other devices made; their records still know them. */
class MergeRepairMigration : Migration {
    override val version: Float = 129f

    override suspend fun invoke(migrationContext: MigrationContext): Boolean {
        migrationContext.mergeRepair.repair()
        return true
    }
}
