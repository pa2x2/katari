package app.katari.upgrade.migrations

import app.katari.core.common.FeatureFlags
import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph
import kotlin.uuid.ExperimentalUuidApi

class InstallationIdMigration : Migration {
    override val name = "installation_id"
    override val isAlways = true

    @OptIn(ExperimentalUuidApi::class)
    override suspend fun invoke(graph: MigrationGraph) {
        val installationId = graph.installationPreferences.installationId
        if (!installationId.isSet()) installationId.set(FeatureFlags.newInstallationId())
    }
}
