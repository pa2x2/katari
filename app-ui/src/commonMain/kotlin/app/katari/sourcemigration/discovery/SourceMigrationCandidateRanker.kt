package app.katari.sourcemigration.discovery

import app.katari.sourcemigration.discovery.model.SourceMigrationDiscoveredCandidate
import app.katari.sourcemigration.session.model.SourceMigrationMatchKind
import com.aallam.similarity.NormalizedLevenshtein
import tachiyomi.domain.entry.model.Entry

internal class SourceMigrationCandidateRanker(
    private val queryFactory: SourceMigrationSearchQueryFactory,
) {
    private val similarity = NormalizedLevenshtein()

    /** Those of [entries], found in one source by searching for [title], whose titles are close enough to it. */
    fun candidates(
        title: String,
        sourcePriority: Int,
        entries: List<Entry>,
    ): List<SourceMigrationDiscoveredCandidate> {
        val normalizedTitle = queryFactory.normalize(title)
        return entries.mapNotNull { entry ->
            val normalizedCandidateTitle = queryFactory.normalize(entry.title)
            val score = when {
                normalizedTitle.isEmpty() || normalizedCandidateTitle.isEmpty() -> 0.0
                else -> similarity.similarity(normalizedTitle, normalizedCandidateTitle)
            }
            if (score < MIN_ELIGIBLE_SCORE) return@mapNotNull null
            SourceMigrationDiscoveredCandidate(
                entry = entry,
                sourcePriority = sourcePriority,
                score = score,
                matchKind = if (normalizedTitle == normalizedCandidateTitle) {
                    SourceMigrationMatchKind.EXACT
                } else {
                    SourceMigrationMatchKind.SIMILAR
                },
            )
        }
    }

    /**
     * [candidates] best first. Among equally good ones in a source, such as a show and a film of the same name, those
     * whose source merges them go first for an entry that is [mergedBySource] itself, and last for any other.
     */
    fun rank(
        candidates: List<SourceMigrationDiscoveredCandidate>,
        mergedBySource: Boolean,
    ): List<SourceMigrationDiscoveredCandidate> {
        return candidates
            .groupBy { it.entry.source to it.entry.url }
            .mapNotNull { (_, duplicates) -> duplicates.maxByOrNull(SourceMigrationDiscoveredCandidate::score) }
            .sortedWith(
                compareBy<SourceMigrationDiscoveredCandidate> { it.matchKind != SourceMigrationMatchKind.EXACT }
                    .thenBy(SourceMigrationDiscoveredCandidate::sourcePriority)
                    .thenByDescending(SourceMigrationDiscoveredCandidate::score)
                    .thenBy { it.entry.mergedBySource != mergedBySource }
                    .thenBy { it.entry.title.lowercase() },
            )
            .take(MAX_CANDIDATES)
    }

    private companion object {
        const val MIN_ELIGIBLE_SCORE = 0.4
        const val MAX_CANDIDATES = 20
    }
}
