package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

class SetupLibraryUpdateMigration : Migration {
    override val name = "setup_library_update"
    override val isAlways = true

    override suspend fun invoke(graph: MigrationGraph) {
        graph.libraryUpdateSchedule.scheduleAll()
    }
}
