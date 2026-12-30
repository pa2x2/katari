package app.katari.sync.client.removal

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.library
import app.katari.sync.client.question.Question
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ArrivedRemovalsTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `many titles taken out elsewhere stay here until answered, and kept they are back everywhere`(): Unit =
        withLibraries { a, b ->
            val library = b.titles()
            a.sql("DELETE FROM merged_entries", "UPDATE entries SET favorite = 0 WHERE profile_id = 1")
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            b.titles() shouldBe library
            b.mergedTitles() shouldBe 2
            b.asked() shouldBe (null to TITLES)

            b.local.questions.answerRemoval(b.question(), keep = true)
            b.local.questions.open().first() shouldBe emptyList()
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.titles() shouldBe library
            a.mergedTitles() shouldBe 2

            // One title is no reason to ask
            a.sql("UPDATE entries SET favorite = 0 WHERE url = '/default/5'")
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            b.titles() shouldBe a.titles()
        }

    @Test
    fun `a profile deleted elsewhere stays here with its titles until answered`(): Unit = withLibraries { a, b ->
        val library = b.titles()
        a.sql("DELETE FROM profiles WHERE uuid = 'work'")
        a.sync() shouldBe SyncOutcome.SYNCED
        b.sync() shouldBe SyncOutcome.SYNCED
        b.titles() shouldBe library
        b.asked() shouldBe ("work" to TITLES)

        b.local.questions.answerRemoval(b.question(), keep = true)
        b.sync() shouldBe SyncOutcome.SYNCED
        a.sync() shouldBe SyncOutcome.SYNCED
        a.titles() shouldBe library
        a.local.questions.open().first() shouldBe emptyList()

        b.sql("DELETE FROM profiles WHERE uuid = 'work'")
        b.sync() shouldBe SyncOutcome.SYNCED
        a.sync() shouldBe SyncOutcome.SYNCED
        a.local.questions.answerRemoval(a.question(), keep = false)
        a.local.rows("SELECT uuid FROM profiles") shouldBe listOf("default")
    }

    /** Devices A and B, both with a second profile and [TITLES] titles in each, two of the first one's merged. */
    private fun withLibraries(test: suspend (SyncingTestDevice, SyncingTestDevice) -> Unit) = runBlocking {
        TestSyncServer(directory, pageSize = 7).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.sql(
                        "INSERT INTO profiles(_id, uuid, name, color_seed, position) VALUES (2, 'work', 'Work', 1, 1)",
                        *(1..TITLES).flatMap { showRows("/default/$it").toList() }.toTypedArray(),
                        *(1..TITLES).flatMap { showRows("/work/$it", profileId = 2).toList() }.toTypedArray(),
                        """
                        INSERT INTO merged_entries(profile_id, target_entry_id, entry_id, position)
                        SELECT 1, (SELECT _id FROM entries WHERE url = '/default/1'), _id, _id
                        FROM entries WHERE url IN ('/default/1', '/default/2')
                        """,
                    )
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED
                    b.titles() shouldBe a.titles()
                    test(a, b)
                }
            }
        }
    }

    private suspend fun SyncingTestDevice.question() =
        local.questions.open().first().single().shouldBeInstanceOf<Question.LargeRemoval>()

    private suspend fun SyncingTestDevice.asked() = question().let { it.profileUuid to it.titles }

    private suspend fun SyncingTestDevice.titles() = local.library().filter { "\"entry\"" in it || "\"profile\"" in it }

    private suspend fun SyncingTestDevice.mergedTitles() = local.rows("SELECT entry_id FROM merged_entries").size

    private companion object {
        const val TITLES = 12
    }
}
