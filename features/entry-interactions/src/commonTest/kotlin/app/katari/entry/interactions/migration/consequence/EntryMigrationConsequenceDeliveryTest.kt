package app.katari.entry.interactions.migration.consequence

import app.katari.entry.interactions.durable.EntryDurableConsequences
import app.katari.entry.interactions.durable.EntryDurableParticipant
import app.katari.entry.interactions.durable.EntryDurablePayload
import app.katari.entry.interactions.migration.EntryMigrationFollowUp
import app.katari.entry.interactions.migration.host.EntryMigrationConsequenceHost
import app.katari.entry.interactions.migration.host.EntryMigrationPendingConsequence
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Test

class EntryMigrationConsequenceDeliveryTest {
    @Test
    fun `a migration completes without waiting for the source's downloads to be deleted`() = runTest {
        val pending = mutableListOf(consequence("a-removal"), consequence("b-progress"))
        val host = mockk<EntryMigrationConsequenceHost> {
            coEvery { pendingConsequences("operation", any()) } answers { pending.toList() }
            coEvery { pendingConsequenceCount("operation") } answers { pending.size.toLong() }
            coEvery { acknowledgeConsequence(any()) } answers {
                val _ = pending.removeAll { it.id == firstArg<String>() }
            }
        }
        val delivery = EntryMigrationConsequenceDelivery(
            host = host,
            consequences = EntryDurableConsequences(
                setOf(
                    participant("a-removal", inBackground = true) { awaitCancellation() },
                    participant("b-progress", inBackground = false) {},
                ),
            ),
            coverOrphanCleanup = mockk(),
        )

        delivery.deliverOperation("operation") shouldBe EntryMigrationFollowUp.COMPLETE

        pending.map { it.participantId }.shouldContainExactly("a-removal")
    }

    private fun participant(id: String, inBackground: Boolean, onDeliver: suspend () -> Unit) =
        object : EntryDurableParticipant<EntryMigrationDurableEvent> {
            override val id = id
            override val deliversInBackground = inBackground
            override suspend fun prepare(event: EntryMigrationDurableEvent): EntryDurablePayload? = null
            override suspend fun deliver(payload: EntryDurablePayload) = onDeliver()
        }

    private fun consequence(participantId: String) = EntryMigrationPendingConsequence(
        id = "operation:$participantId",
        operationId = "operation",
        profileId = 3,
        participantId = participantId,
        schemaVersion = 1,
        payload = "payload",
        attempts = 0,
    )
}
