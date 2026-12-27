package app.katari.sourcemigration.discovery.model

import app.katari.sourcemigration.session.model.SourceMigrationDiscoveryFailureReason
import app.katari.sourcemigration.session.model.SourceMigrationMatchKind
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.model.Entry

data class SourceMigrationDiscoveryRequest(
    val sourceTitle: String,
    /** The entry's other names, each searched for only in a source where the ones before it found nothing. */
    val alternativeTitles: List<String>,
    val entryType: EntryType,
    /** Whether the entry's source merges it, as it does a show of several seasons. */
    val mergedBySource: Boolean,
    val targetSourceIds: List<Long>,
    val depth: SourceMigrationSearchDepth = SourceMigrationSearchDepth.STANDARD,
) {
    init {
        require(sourceTitle.isNotBlank()) { "Migration discovery title must not be blank" }
        require(targetSourceIds.isNotEmpty()) { "Migration discovery requires target sources" }
        require(targetSourceIds.distinct().size == targetSourceIds.size) {
            "Migration discovery target sources must be unique"
        }
    }
}

enum class SourceMigrationSearchDepth {
    STANDARD,
    BROAD,
}

data class SourceMigrationDiscoveredCandidate(
    val entry: Entry,
    val sourcePriority: Int,
    val score: Double,
    val matchKind: SourceMigrationMatchKind,
)

data class SourceMigrationDiscoveryResult(
    val candidates: List<SourceMigrationDiscoveredCandidate>,
    val failures: List<SourceMigrationSourceFailure>,
)

data class SourceMigrationSourceFailure(
    val sourceId: Long,
    val reason: SourceMigrationDiscoveryFailureReason,
    val retryable: Boolean,
    val detail: String? = null,
)
