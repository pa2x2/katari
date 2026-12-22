package app.katari.sourcemigration.execution

import app.katari.sourcemigration.session.model.SourceMigrationSession

sealed interface SourceMigrationExecutionRunResult {
    data class Completed(val session: SourceMigrationSession) : SourceMigrationExecutionRunResult

    data object Paused : SourceMigrationExecutionRunResult

    data object SessionMissing : SourceMigrationExecutionRunResult

    data object NoWork : SourceMigrationExecutionRunResult
}
