package app.katari.sourcemigration.extension

import app.katari.core.platform.network.NetworkConnectivity
import app.katari.entry.interactions.migration.EntryMigrationFeature
import app.katari.entry.interactions.migration.EntryMigrationOperationKey
import app.katari.entry.interactions.migration.EntryMigrationPreparationResult
import app.katari.entry.interactions.migration.EntryMigrationPrepareIntent
import app.katari.sourcemigration.session.SourceMigrationSessionStore
import app.katari.sourcemigration.session.model.ExtensionMoveDraft
import app.katari.sourcemigration.session.model.ExtensionMoveSessionDraft
import app.katari.sourcemigration.work.SourceMigrationWorkScheduler
import eu.kanade.tachiyomi.extension.model.Extension
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.entry.adapter.toEntry
import tachiyomi.domain.entry.interactor.NetworkToLocalEntry
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.entry.repository.EntryRepository
import java.util.UUID

/**
 * Moves the library's series to where their extensions' source migrators say they are now. The moves run as a
 * migration session of the extension's own, so they survive a restart and the person can see what moved.
 *
 * Only what stays in place records that it went through the migrators. A series that moved away doesn't, so one whose
 * move failed, or that comes back to the library from a backup, is moved the next time.
 */
internal class ExtensionSeriesMover(
    private val entryRepository: EntryRepository,
    private val networkToLocalEntry: NetworkToLocalEntry,
    private val migration: EntryMigrationFeature,
    private val sessions: SourceMigrationSessionStore,
    private val versions: SourceMigratorVersionStore,
    private val scheduler: SourceMigrationWorkScheduler,
    private val connectivity: NetworkConnectivity,
) {
    /** Offers [profileId]'s series to the migrators of [extensions], every loaded extension. */
    suspend fun move(profileId: Long, extensions: List<Extension.Loaded>) {
        sessions.queuedExtensionMoves(profileId).forEach { val _ = scheduler.startExecution(it) }
        extensions.forEach { extension ->
            try {
                val chain = extension.chain(extensions) ?: return@forEach
                move(profileId, extension, chain)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                logcat(LogPriority.ERROR, e) { "Failed to move the series of ${extension.pkgName}" }
            }
        }
    }

    private fun Extension.Loaded.chain(extensions: List<Extension.Loaded>): SourceMigratorChain? {
        val migrators = migrators?.createMigrators().orEmpty().ifEmpty { return null }
        return SourceMigratorChain(
            migrators = migrators,
            ownSourceIds = sources.mapTo(HashSet()) { it.id },
            providedElsewhere = extensions.filter { it.pkgName != pkgName }
                .flatMapTo(HashSet()) { other -> other.sources.map { it.id } },
        )
    }

    private suspend fun move(profileId: Long, extension: Extension.Loaded, chain: SourceMigratorChain) {
        val reached = versions.versions(profileId, extension.pkgName)
        val busy = sessions.activeEntryIds(profileId)
        val offered = entryRepository.getFavoritesByProfile(profileId)
            .filter { it.source in chain.sourceIds && it.id !in busy }
            .map { it to (reached[it.id] ?: 0) }
            .filter { (_, version) -> version < chain.version }
        if (offered.isEmpty()) return

        val (moved, stayed) = chain.run(offered).partition { it.isMoved }
        versions.raise(extension.pkgName, stayed.associate { it.entry.id to it.version })
        if (moved.isEmpty()) return

        // Where a series moves is read from its source before it moves
        val _ = connectivity.state().first { it.isOnline }
        val series = moved.withoutSuppliedMembers()
        val targets = networkToLocalEntry(series.map { it.series.toEntry(it.sourceId) }, profileId)
        val moves = series.zip(targets) { result, target -> Move(result, target) }.toDrafts()
        // Between the two the session would wait for the next start
        withContext(NonCancellable) {
            val sessionId = sessions.createExtensionMove(ExtensionMoveSessionDraft(profileId, extension.name, moves))
            versions.raise(
                extension.pkgName,
                series.zip(targets).groupBy({ (_, target) -> target.id }, { (result, _) -> result.version })
                    .mapValues { (_, versions) -> versions.min() },
            )
            val _ = scheduler.startExecution(sessionId)
        }
    }

    /** Leaves out the titles of a merged series its source lists that moves as well, since it brings them along. */
    private suspend fun List<SourceMigratorChain.Result>.withoutSuppliedMembers(): List<SourceMigratorChain.Result> {
        val roots = filter { it.entry.mergedBySource }.mapTo(HashSet()) { it.entry.id }
        if (roots.isEmpty()) return this
        val bringing = migration.mergedEntriesBringing(map { it.entry })
        return filter { bringing[it.entry.id]?.id !in roots }
    }

    private suspend fun List<Move>.toDrafts(): List<ExtensionMoveDraft> {
        val order = inMoveOrder(sourceId = { it.result.entry.id }, targetId = { it.target.id })
        val left = HashSet<Long>()
        val filled = HashSet<Long>()
        return order.ordered.map { move ->
            val joins = !filled.add(move.target.id) || (move.target.favorite && move.target.id !in left)
            left += move.result.entry.id
            move.toDraft(joins)
        } + order.circular.map { move ->
            ExtensionMoveDraft(
                source = move.result.entry,
                target = move.target,
                operationKey = newOperationKey(),
                options = emptySet(),
                joinsSeries = false,
                rejection = REJECTION_CIRCULAR,
            )
        }
    }

    private suspend fun Move.toDraft(joins: Boolean): ExtensionMoveDraft {
        val key = newOperationKey()
        val preparation = migration.prepare(EntryMigrationPrepareIntent(result.entry, target, key, sameSeries = true))
        return ExtensionMoveDraft(
            source = result.entry,
            target = target,
            operationKey = key,
            options = (preparation as? EntryMigrationPreparationResult.Ready)?.availableOptions.orEmpty(),
            joinsSeries = joins,
            rejection = when (preparation) {
                is EntryMigrationPreparationResult.Ready -> null
                is EntryMigrationPreparationResult.Rejected -> preparation.reason.name
                is EntryMigrationPreparationResult.OperationalFailure -> REJECTION_PREPARATION
            },
        )
    }

    private fun newOperationKey() = EntryMigrationOperationKey(UUID.randomUUID().toString())

    private class Move(val result: SourceMigratorChain.Result, val target: Entry)

    private companion object {
        const val REJECTION_CIRCULAR = "CIRCULAR_MOVE"
        const val REJECTION_PREPARATION = "PAIR_PREPARATION_FAILED"
    }
}
