package app.katari.sourcemigration.discovery

import app.katari.entry.interactions.catalogue.EntryCatalogueFeature
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchRequest
import app.katari.entry.interactions.catalogue.EntryCatalogueSearchResult
import app.katari.entry.interactions.catalogue.EntryCatalogueSourceResolution
import app.katari.entry.interactions.catalogue.EntryCatalogueUnavailableReason
import app.katari.sourcemigration.discovery.model.SourceMigrationDiscoveredCandidate
import app.katari.sourcemigration.discovery.model.SourceMigrationDiscoveryRequest
import app.katari.sourcemigration.discovery.model.SourceMigrationDiscoveryResult
import app.katari.sourcemigration.discovery.model.SourceMigrationSearchDepth
import app.katari.sourcemigration.discovery.model.SourceMigrationSourceFailure
import app.katari.sourcemigration.session.model.SourceMigrationDiscoveryFailureReason
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.source.service.awaitSourcesInitialized
import java.util.concurrent.ConcurrentHashMap

class SourceMigrationCandidateDiscovery internal constructor(
    private val catalogue: EntryCatalogueFeature,
    private val queryFactory: SourceMigrationSearchQueryFactory = SourceMigrationSearchQueryFactory(),
    private val ranker: SourceMigrationCandidateRanker = SourceMigrationCandidateRanker(queryFactory),
    maxConcurrentSources: Int = DEFAULT_CONCURRENT_SOURCES,
) {
    private val sourcePermits = Semaphore(maxConcurrentSources)
    private val sourceLocks = ConcurrentHashMap<Long, Mutex>()

    init {
        require(maxConcurrentSources > 0) { "Migration discovery concurrency must be positive" }
    }

    suspend fun discover(request: SourceMigrationDiscoveryRequest): SourceMigrationDiscoveryResult {
        // The discovery worker can start with the process, and a target source that hasn't loaded yet would be
        // reported as missing for good
        awaitSourcesInitialized(catalogue.isInitialized)
        val sourceResults = supervisorScope {
            request.targetSourceIds.mapIndexed { sourcePriority, sourceId ->
                async {
                    discoverSource(request, sourceId, sourcePriority)
                }
            }.awaitAll()
        }
        return SourceMigrationDiscoveryResult(
            candidates = ranker.rank(sourceResults.flatMap(SourceResult::candidates), request.mergedBySource),
            failures = sourceResults.mapNotNull(SourceResult::failure),
        )
    }

    private suspend fun discoverSource(
        request: SourceMigrationDiscoveryRequest,
        sourceId: Long,
        sourcePriority: Int,
    ): SourceResult {
        val resolution = catalogue.source(sourceId)
        if (resolution !is EntryCatalogueSourceResolution.Available) {
            return SourceResult(
                failure = SourceMigrationSourceFailure(
                    sourceId = sourceId,
                    reason = when (resolution) {
                        is EntryCatalogueSourceResolution.Missing -> {
                            SourceMigrationDiscoveryFailureReason.SOURCE_MISSING
                        }
                        is EntryCatalogueSourceResolution.Unsupported -> {
                            SourceMigrationDiscoveryFailureReason.CATALOGUE_UNSUPPORTED
                        }
                        is EntryCatalogueSourceResolution.Available -> error("Handled above")
                    },
                    retryable = false,
                ),
            )
        }
        val supportedTypes = resolution.source.supportedEntryTypes
        if (supportedTypes != null && request.entryType !in supportedTypes) {
            return SourceResult(
                failure = SourceMigrationSourceFailure(
                    sourceId = sourceId,
                    reason = SourceMigrationDiscoveryFailureReason.ENTRY_TYPE_UNSUPPORTED,
                    retryable = false,
                ),
            )
        }

        return sourcePermits.withPermit {
            sourceLocks.getOrPut(sourceId) { Mutex() }.withLock {
                searchSource(request, sourceId, sourcePriority)
            }
        }
    }

    private suspend fun searchSource(
        request: SourceMigrationDiscoveryRequest,
        sourceId: Long,
        sourcePriority: Int,
    ): SourceResult {
        var result = searchSource(
            request.sourceTitle,
            queryFactory.queries(request.sourceTitle, request.depth),
            request.entryType,
            sourceId,
            sourcePriority,
        )
        for (name in request.alternativeTitles) {
            if (result.candidates.isNotEmpty() || result.failure != null) break
            // One query a name, whatever the depth: an entry can have dozens
            val queries = queryFactory.queries(name, SourceMigrationSearchDepth.STANDARD)
            result = searchSource(name, queries, request.entryType, sourceId, sourcePriority)
        }
        return result
    }

    /** Searches [sourceId] with [queries], which look for [title]. */
    private suspend fun searchSource(
        title: String,
        queries: List<String>,
        entryType: EntryType,
        sourceId: Long,
        sourcePriority: Int,
    ): SourceResult {
        val entries = mutableListOf<Entry>()
        var failure: SourceMigrationSourceFailure? = null
        try {
            for (query in queries) {
                val request = EntryCatalogueSearchRequest(sourceId = sourceId, query = query, requiredType = entryType)
                when (val result = catalogue.search(request)) {
                    is EntryCatalogueSearchResult.Success -> entries += result.entries
                    is EntryCatalogueSearchResult.Unavailable -> failure = result.toFailure(sourceId)
                    is EntryCatalogueSearchResult.Failed -> failure = searchFailure(sourceId, result.cause)
                }
                if (failure != null) break
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            failure = searchFailure(sourceId, error)
        }
        return SourceResult(candidates = ranker.candidates(title, sourcePriority, entries), failure = failure)
    }

    private fun searchFailure(sourceId: Long, cause: Throwable) = SourceMigrationSourceFailure(
        sourceId = sourceId,
        reason = SourceMigrationDiscoveryFailureReason.SEARCH_FAILED,
        retryable = true,
        detail = cause.message,
    )

    private fun EntryCatalogueSearchResult.Unavailable.toFailure(sourceId: Long): SourceMigrationSourceFailure {
        val failureReason = when (reason) {
            EntryCatalogueUnavailableReason.SOURCE_MISSING -> SourceMigrationDiscoveryFailureReason.SOURCE_MISSING
            EntryCatalogueUnavailableReason.CATALOGUE_UNSUPPORTED,
            EntryCatalogueUnavailableReason.LATEST_UNSUPPORTED,
            EntryCatalogueUnavailableReason.FEEDS_UNSUPPORTED,
            -> SourceMigrationDiscoveryFailureReason.CATALOGUE_UNSUPPORTED
        }
        return SourceMigrationSourceFailure(
            sourceId = sourceId,
            reason = failureReason,
            retryable = false,
        )
    }

    private data class SourceResult(
        val candidates: List<SourceMigrationDiscoveredCandidate> = emptyList(),
        val failure: SourceMigrationSourceFailure? = null,
    )

    private companion object {
        const val DEFAULT_CONCURRENT_SOURCES = 4
    }
}
