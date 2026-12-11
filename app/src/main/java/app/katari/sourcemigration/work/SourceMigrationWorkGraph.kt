package app.katari.sourcemigration.work

import app.katari.core.metro.AppCoroutineScope
import app.katari.sourcemigration.discovery.SourceMigrationDiscoveryRunner
import app.katari.sourcemigration.execution.SourceMigrationExecutionRunner
import kotlinx.coroutines.CoroutineScope

/** Graph entry points of the Source Migration workers, which Android constructs. */
interface SourceMigrationWorkGraph {
    val sourceMigrationDiscoveryRunner: SourceMigrationDiscoveryRunner
    val sourceMigrationExecutionRunner: SourceMigrationExecutionRunner
    val sourceMigrationWorkScheduler: SourceMigrationWorkScheduler
    val sourceMigrationNotifier: SourceMigrationNotifier
    val sourceMigrationReviewVisibility: SourceMigrationReviewVisibility

    @AppCoroutineScope
    val appScope: CoroutineScope
}
