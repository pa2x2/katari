package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

class SetupBackupCreateMigration : Migration {
    override val name = "setup_backup_create"
    override val isAlways = true

    override suspend fun invoke(graph: MigrationGraph) {
        graph.backupCreateSchedule.setupTask()
    }
}
