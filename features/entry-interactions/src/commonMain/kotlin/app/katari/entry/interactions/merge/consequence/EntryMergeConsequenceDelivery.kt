package app.katari.entry.interactions.merge.consequence

import app.katari.entry.interactions.durable.EntryDurablePayload
import app.katari.entry.interactions.durable.EntryDurableRecord
import app.katari.entry.interactions.durable.EntryDurableRetryLoop
import app.katari.entry.interactions.merge.EntryMergeFollowUp
import app.katari.entry.interactions.merge.consequence.legacy.EntryMergeLegacyConsequenceDelivery
import app.katari.entry.interactions.merge.host.EntryMergeHost
import app.katari.entry.interactions.merge.host.EntryMergePendingConsequence
import kotlinx.coroutines.CancellationException

internal class EntryMergeConsequenceDelivery(
    private val host: EntryMergeHost,
    private val consequences: EntryMergeDurableConsequences,
    private val legacy: EntryMergeLegacyConsequenceDelivery? = null,
    private val clockMillis: () -> Long = System::currentTimeMillis,
) {
    private val retryLoop = EntryDurableRetryLoop()

    /** Delivers what the operation's caller waits for and leaves the rest to the retry loop. */
    suspend fun deliverOperation(operationId: String): EntryMergeFollowUp {
        val (background, awaited) = host.pendingConsequences(DEFAULT_BATCH_SIZE).filter {
            it.operationId == operationId
        }
            .partition { consequences.deliversInBackground(it.participantId) }
        val failures = awaited.count { !deliverSafely(it) }
        val unexpectedlyPending = host.pendingConsequenceCount(operationId) > background.size
        if (background.isNotEmpty()) retryLoop.wake()
        return if (failures == 0 && !unexpectedlyPending) {
            EntryMergeFollowUp.COMPLETE
        } else {
            EntryMergeFollowUp.PENDING
        }
    }

    suspend fun deliverPending(limit: Int = DEFAULT_BATCH_SIZE) {
        host.pendingConsequences(limit)
            // The quick ones don't wait behind a long one
            .sortedBy { consequences.deliversInBackground(it.participantId) }
            .forEach { consequence -> val _ = deliverSafely(consequence) }
    }

    suspend fun runRetryLoop() {
        retryLoop.run { deliverPending() }
    }

    /** Whether it was delivered; a failure waits for its next try. */
    private suspend fun deliverSafely(consequence: EntryMergePendingConsequence): Boolean {
        return try {
            val record = if (legacy?.handles(consequence) == true) {
                legacy.deliver(consequence)
                null
            } else {
                consequence.record().also { consequences.deliver(it) }
            }
            host.acknowledgeConsequence(consequence.id)
            record?.let { consequences.discardRecord(it) }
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

private fun EntryMergePendingConsequence.record() = EntryDurableRecord(
    participantId = participantId,
    payload = EntryDurablePayload(schemaVersion, payload),
)
