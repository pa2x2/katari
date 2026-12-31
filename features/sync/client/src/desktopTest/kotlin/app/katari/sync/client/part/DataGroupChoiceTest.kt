package app.katari.sync.client.part

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DataGroupChoiceTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `history kept here neither leaves nor arrives, and merges once on again though cut off on the way`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.sql(
                            *showRows("/show", read = 1),
                            "INSERT INTO history(entry_id, chapter_id, last_read, time_read) " +
                                "SELECT entry_id, _id, 1000, 0 FROM chapters",
                        )
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.choiceChanges.syncData(DataGroup.HISTORY, on = false)

                        a.sql("UPDATE history SET last_read = 2000")
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.lastRead() shouldBe 1000

                        // Made after A's, so it wins once B syncs history again
                        b.sql("UPDATE history SET last_read = 3000")
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.lastRead() shouldBe 2000

                        // Closed right after the choice was saved, before any record followed it
                        b.preferences.choicesFollowed.set(false)
                        b.preferences.dataOff.set(emptySet())
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.lastRead() shouldBe 3000
                        b.lastRead() shouldBe 3000
                    }
                }
            }
        }

    @Test
    fun `what a device deletes while it keeps the part to itself stays elsewhere and comes back to it`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.sql(
                            *showRows("/show", read = 1),
                            "INSERT INTO history(entry_id, chapter_id, last_read, time_read) " +
                                "SELECT entry_id, _id, 1000, 0 FROM chapters",
                            "INSERT INTO categories(profile_id, name, sort, flags) VALUES (1, 'Reading', 1, 0)",
                            "INSERT INTO entries_categories(profile_id, entry_id, category_id) " +
                                "SELECT 1, E._id, C._id FROM entries E, categories C WHERE C.name = 'Reading'",
                        )
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED
                        val whole = a.library()
                        b.library() shouldBe whole

                        val parts = listOf(DataGroup.HISTORY, DataGroup.CATEGORIES)
                        parts.forEach { b.choiceChanges.syncData(it, on = false) }
                        b.sql("DELETE FROM history", "DELETE FROM categories WHERE name = 'Reading'")
                        parts.forEach { b.choiceChanges.syncData(it, on = true) }
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.library() shouldBe whole
                        b.library() shouldBe whole
                    }
                }
            }
        }

    @Test
    fun `covers synced again take the one set last, and a missing one is fetched rather than removed`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.sql(*showRows("/set"), *showRows("/missing"))
                        a.local.setCustomCover("/missing", "kept".toByteArray())
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED

                        b.choiceChanges.syncData(DataGroup.COVERS, on = false)
                        b.local.setCustomCover("/set", "older".toByteArray())
                        b.local.files.coverCache.getCustomCoverFile(b.entryId("/missing")).delete() shouldBe true
                        delay(20)
                        a.local.setCustomCover("/set", "newer".toByteArray())
                        delay(20)
                        // An edit b records after the newer cover was set must not make its older one count as later
                        b.sql("UPDATE chapters SET read = 1")
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.choiceChanges.syncData(DataGroup.COVERS, on = true)
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        listOf(a, b).forEach {
                            it.local.customCover("/set")?.decodeToString() shouldBe "newer"
                            it.local.customCover("/missing")?.decodeToString() shouldBe "kept"
                        }
                    }
                }
            }
        }

    private suspend fun SyncingTestDevice.lastRead(): Long =
        local.rows("SELECT CAST(last_read AS TEXT) FROM history").single().toLong()
}
