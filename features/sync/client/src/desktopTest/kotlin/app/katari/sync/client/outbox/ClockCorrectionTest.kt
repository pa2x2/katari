package app.katari.sync.client.outbox

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ClockCorrectionTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `what a device changed while its clock ran a year ahead reaches the others once it is right`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.sql(
                            *showRows("/show", episodes = 3),
                            "INSERT INTO categories(name, sort, flags) VALUES ('Later', 1, 0)",
                        )
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED

                        a.sql(
                            "UPDATE sync_clock SET issued_physical = strftime('%s', 'now') * 1000 + 31536000000",
                            "UPDATE chapters SET read = 1 WHERE url = '/show/1'",
                            "DELETE FROM categories WHERE name = 'Later'",
                        )
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.library() shouldBe a.library()
                        b.local.rows("SELECT name FROM categories WHERE _id > 0") shouldBe emptyList()

                        // Dated a year ahead still, the mark would win over taking it back later
                        b.sql("UPDATE chapters SET read = 0 WHERE url = '/show/1'")
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.local.rows("SELECT read FROM chapters WHERE url = '/show/1'") shouldBe listOf("0")
                    }
                }
            }
        }
}
