package app.katari.entry.interactions.migration.consequence

import app.katari.entry.interactions.durable.EntryDurableConsequences
import app.katari.entry.interactions.durable.EntryDurablePayload
import app.katari.entry.interactions.durable.EntryDurableRecord
import app.katari.entry.interactions.durable.EntryDurableRetryLoop
import app.katari.entry.interactions.migration.EntryMigrationFollowUp
import app.katari.entry.interactions.migration.consequence.cover.EntryMigrationCustomCoverOrphanCleanup
import app.katari.entry.interactions.migration.host.EntryMigrationConsequenceHost
import app.katari.entry.interactions.migration.host.EntryMigrationPendingConsequence
import kotlinx.coroutines.CancellationException

internal class EntryMigrationConsequenceDelivery(
    private val host: EntryMigrationConsequenceHost,
    private val consequences: EntryDurableConsequences<EntryMigrationDurableEvent>,
    private val coverOrphanCleanup: EntryMigrationCustomCoverOrphanCleanup,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    private val retryLoop = EntryDurableRetryLoop()

    /** Delivers what the operation's caller waits for and leaves the rest to the retry loop. */
    suspend fun deliverOperation(operationId: String): EntryMigrationFollowUp {
        val (background, awaited) = host.pendingConsequences(operationId, DEFAULT_BATCH_SIZE)
            .partition { consequences.deliversInBackground(it.participantId) }
        val failures = awaited.count { !deliverSafely(it) }
        val unexpectedlyPending = host.pendingConsequenceCount(operationId) > background.size
        if (background.isNotEmpty()) retryLoop.wake()
        return if (failures == 0 && !unexpectedlyPending) {
            EntryMigrationFollowUp.COMPLETE
        } else {
            EntryMigrationFollowUp.INCOMPLETE
        }
    }

    suspend fun deliverPending(limit: Int = DEFAULT_BATCH_SIZE) {
        host.pendingConsequences(limit)
            // The quick ones don't wait behind a long one
            .sortedBy { consequences.deliversInBackground(it.participantId) }
            .forEach { consequence -> val _ = deliverSafely(consequence) }
    }

    suspend fun runRetryLoop() {
        try {
            coverOrphanCleanup.cleanup()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Delivery still starts when optional cleanup cannot inspect its durable records.
        }
        retryLoop.run { deliverPending() }
    }

    /** Whether it was delivered; a failure waits for its next try. */
    private suspend fun deliverSafely(consequence: EntryMigrationPendingConsequence): Boolean {
        return try {
            val record = consequence.record()
            consequences.deliver(record)
            host.acknowledgeConsequence(consequence.id)
            consequences.discard(listOf(record))
            true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            host.recordConsequenceFailure(
                consequenceId = consequence.id,
                message = error.message ?: error::class.qualifiedName.orEmpty(),
                retryAtMillis = clockMillis() + EntryDurableRetryLoop.RETRY_DELAY_MILLIS,
            )
            false
        }
    }

    private companion object {
        const val DEFAULT_BATCH_SIZE = 100
    }
}

private fun EntryMigrationPendingConsequence.record() = EntryDurableRecord(
    participantId = participantId,
    payload = EntryDurablePayload(schemaVersion, payload),
)
