package app.katari.sourcemigration.session.model

import app.katari.entry.interactions.migration.EntryMigrationOption
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class SourceMigrationSessionId(val value: String) {
    init {
        require(value.isNotBlank()) { "Source Migration session ID must not be blank" }
    }
}

enum class SourceMigrationSessionStage {
    DRAFT,
    DISCOVERY_QUEUED,
    DISCOVERING,
    DISCOVERY_PAUSED,
    REVIEW_REQUIRED,
    EXECUTION_QUEUED,
    EXECUTING,
    EXECUTION_PAUSED,
    COMPLETED,
    CANCELLED,
    FAILED,
    ;

    val isTerminal: Boolean
        get() = this == COMPLETED || this == CANCELLED || this == FAILED
}

data class SourceMigrationSession(
    val id: SourceMigrationSessionId,
    val profileId: Long,
    val originSourceId: Long,
    val stage: SourceMigrationSessionStage,
    val targetSourceIds: List<Long>,
    val selectedOptions: Set<EntryMigrationOption>,
    val cancellationRequested: Boolean,
    val errorCode: String?,
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long,
    val completedAt: Long?,
    val groups: List<SourceMigrationSessionGroup>,
    val items: List<SourceMigrationSessionItem>,
    /** The extension that moves its own series with this session; null for one the person started. */
    val extensionName: String?,
) {
    /** Whether its review has something to show. What an extension moved is only seen there, once it is done. */
    val opensReview: Boolean
        get() = !stage.isTerminal || (extensionName != null && stage == SourceMigrationSessionStage.COMPLETED)

    /** Whether an extension only tries again what it couldn't move before, which happens at every start. */
    val isExtensionRetry: Boolean
        get() = extensionName != null && items.all { it.executionAttempts > 0 }

    val includedReadyCount: Int
        get() = items.count(SourceMigrationSessionItem::isIncludedAndReady)
}
