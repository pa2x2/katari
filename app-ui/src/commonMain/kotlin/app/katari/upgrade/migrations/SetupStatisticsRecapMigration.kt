package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

class SetupStatisticsRecapMigration : Migration {
    override val name = "setup_statistics_recap"
    override val isAlways = true

    override suspend fun invoke(graph: MigrationGraph) {
        graph.statisticsRecapSchedule.setupTask()
    }
}
