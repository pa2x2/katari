package app.katari.upgrade.migrations

import app.katari.upgrade.Migration
import app.katari.upgrade.MigrationGraph

/**
 * Sync used to leave the history, positions and choices of a title moved to another profile recorded under the old one,
 * so a device that joined the account later, or was the only one without that profile, never got them.
 */
class ProfileMovesMigration : Migration {
    override val name = "profile_moves"

    override suspend fun invoke(graph: MigrationGraph) = graph.profileMoveCarrying.repair()
}
