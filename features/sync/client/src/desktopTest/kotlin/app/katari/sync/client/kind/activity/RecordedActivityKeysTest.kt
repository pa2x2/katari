package app.katari.sync.client.kind.activity

import app.katari.sync.client.RecordExchange
import app.katari.sync.client.SyncTestDevice
import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.account.AccountCall
import app.katari.sync.client.firstsync.ExistingRows
import app.katari.sync.client.firstsync.ProfileChoice
import app.katari.sync.client.firstsync.ProfilePairing
import app.katari.sync.client.firstsync.SettingsWinner
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class RecordedActivityKeysTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `rows recorded again after a migration hold nothing new`(): Unit = runBlocking {
        val exchange = RecordExchange()
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                migratedWithActivity(exchange, a, b)

                // Signing in again to the same account keeps the records and records every row over them
                ExistingRows(b.driver, b.handler, b.drain).recordKept { _, _ -> }

                exchange.pushFrom(b).shouldBeEmpty()
            }
        }
    }

    @Test
    fun `syncing again after a migration settles its activity once`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.sql(*READ_ENTRY)
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED
                    a.sql(*MIGRATION)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.sync() shouldBe SyncOutcome.SYNCED

                    // Syncing again starts over with no records, naming the entry the activity moved to
                    b.syncAgain()
                    b.sync() shouldBe SyncOutcome.SYNCED
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.sync() shouldBe SyncOutcome.SYNCED
                    val positions = listOf(a, b).map { it.connection.state().position }
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.sync() shouldBe SyncOutcome.SYNCED

                    // Nothing is sent back and forth any more
                    listOf(a, b).map { it.connection.state().position } shouldBe positions
                    b.library() shouldBe a.library()
                    listOf(a, b).forEach { device ->
                        device.local.rows("SELECT event_id FROM activity_completion_events").size shouldBe 1
                    }
                }
            }
        }
    }

    @Test
    fun `syncing again counts the reading of a chapter the source dropped once`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.sql(*READ_ENTRY)
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED

                    b.sql("DELETE FROM chapters")
                    b.syncAgain()
                    b.sync() shouldBe SyncOutcome.SYNCED
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.sync() shouldBe SyncOutcome.SYNCED

                    listOf(a, b).forEach { device ->
                        device.local.rows("SELECT duration FROM activity_segments") shouldBe listOf("300")
                        device.local.rows("SELECT event_id FROM activity_completion_events").size shouldBe 1
                    }
                }
            }
        }
    }

    private suspend fun SyncingTestDevice.syncAgain() {
        account.stopSyncing() shouldBe AccountCall.Done(Unit)
        account.startSyncing() shouldBe AccountCall.Done(true)
        val proposal = account.firstSyncProposal().shouldBeInstanceOf<AccountCall.Done<List<ProfilePairing>>>().value
        account.answerFirstSync(
            proposal.map { ProfileChoice(it.profileId, it.pairedWith?.uuid, SettingsWinner.ACCOUNT) },
        )
    }

    /** [a] reads an entry, then migrates it, which takes the session and the completion to the new entry on both. */
    private suspend fun migratedWithActivity(exchange: RecordExchange, a: SyncTestDevice, b: SyncTestDevice) {
        a.startSync(deviceId = 1)
        b.startSync(deviceId = 2)
        a.sql(*READ_ENTRY)
        exchange.settle(listOf(a, b))
        a.sql(*MIGRATION)
        exchange.settle(listOf(a, b))
    }

    private companion object {
        /** An entry read once: a session and the completion of its chapter. */
        val READ_ENTRY = arrayOf(
            """
            INSERT INTO source_identities(local_key, id_scheme, external_id)
            VALUES (-2, 'aniyomi', 777), (-3, 'aniyomi', 888)
            """,
            "INSERT INTO entries(_id, source, url, title, favorite, type) VALUES (1, -2, '/old', 'Book', 1, 'book')",
            "INSERT INTO chapters(_id, entry_id, url, name, chapter_number) VALUES (10, 1, '/old/1', 'Book', 1)",
            """
            INSERT INTO activity_sessions(session_id, entry_id, started_at, ended_at, duration)
            VALUES ('session', 1, 700, 1000, 300)
            """,
            """
            INSERT INTO activity_segments(
                session_id, chapter_id, local_date, time_zone_id, started_at, ended_at, duration
            )
            VALUES ('session', 10, '2026-12-01', 'Europe/Warsaw', 700, 1000, 300)
            """,
            """
            INSERT INTO activity_completion_events(
                event_id, entry_id, chapter_id, session_id, occurred_at, local_date, time_zone_id, cause
            )
            VALUES ('completion', 1, 10, 'session', 1000, '2026-12-01', 'Europe/Warsaw', 'consumption')
            """,
        )

        /** The entry migrated in replace mode as local migration does, its activity moving to the new entry. */
        val MIGRATION = arrayOf(
            "INSERT INTO entries(_id, source, url, title, favorite, type) VALUES (2, -3, '/new', 'Book', 1, 'book')",
            """
            INSERT INTO entry_migration_operations(
                operation_id, intent_fingerprint, profile_id, source_entry_id, target_entry_id, mode, created_at
            )
            VALUES ('operation', 'REPLACE:CHILD_STATE', 1, 1, 2, 'REPLACE', 0)
            """,
            "UPDATE entries SET favorite = 0 WHERE _id = 1",
            "UPDATE activity_sessions SET entry_id = 2 WHERE entry_id = 1",
            "UPDATE activity_completion_events SET entry_id = 2 WHERE entry_id = 1",
        )
    }
}
