package app.katari.sync.client.kind.chapter

import app.katari.sync.client.RecordExchange
import app.katari.sync.client.SyncTestDevice
import app.katari.sync.client.library
import app.katari.sync.protocol.record.SequencedRecord
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class RenamedChapterTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a chapter one device's refresh found at a new URL moves there on the other, with its marks and history`():
        Unit = runBlocking {
        val exchange = RecordExchange()
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                a.startSync(deviceId = 1)
                b.startSync(deviceId = 2)
                a.sql(
                    "INSERT INTO source_identities(local_key, id_scheme, external_id) VALUES (-2, 'aniyomi', 777)",
                    "INSERT INTO entries(_id, source, url, title, favorite, type) VALUES (1, -2, '/show', 'Show', 1, 'anime')",
                    """
                    INSERT INTO chapters(_id, entry_id, url, name, chapter_number, read)
                    VALUES (10, 1, '/show/1', 'Episode 1', 1, 1), (11, 1, '/show/2', 'Episode 2', 2, 0)
                    """,
                    "INSERT INTO history(entry_id, chapter_id, last_read, time_read) VALUES (1, 10, 1000, 600)",
                )
                exchange.settle(listOf(a, b))

                // The source moved its episodes, which A's refresh matched to the rows it had
                a.sql(
                    "UPDATE chapters SET url = '/show/e1' WHERE _id = 10",
                    "UPDATE chapters SET url = '/show/e2' WHERE _id = 11",
                )
                exchange.settle(listOf(a, b))

                // The episode nobody marked moves as well, as B holds every episode A listed
                b.library().filter { it.startsWith("""["chapter"""") || it.startsWith("""["history"""") } shouldBe
                    listOf(
                        """["chapter","/show","/show/e1",1,0]""",
                        """["chapter","/show","/show/e2",0,0]""",
                        """["history","/show/e1",1000,600]""",
                    )
            }
        }
    }

    @Test
    fun `a chapter that moves between two URLs keeps its marks and positions, also for a device that joins later`():
        Unit = runBlocking {
        val exchange = RecordExchange()
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                a.startSync(deviceId = 1)
                b.startSync(deviceId = 2)
                a.sql(*SHOW, "UPDATE chapters SET read = 1")
                val sent = mutableListOf<SequencedRecord>()
                exchange.settle(listOf(a, b)) { records -> records.also { sent += it } }

                // Each device's version of the extension names the episode its own way, and one reads on meanwhile
                repeat(4) { round ->
                    delay(5)
                    val (url, mover, reader) =
                        if (round % 2 == 0) Triple("/show/e1", a, b) else Triple("/show/1", b, a)
                    mover.sql(
                        "UPDATE chapters SET url = '$url'",
                        "UPDATE entry_progress_state SET resource_key = '$url'",
                    )
                    reader.sql(
                        "UPDATE entry_progress_state SET position = ${100 + round}, " +
                            "locator_updated_at = ${System.currentTimeMillis()}",
                    )
                    delay(5)
                    exchange.settle(listOf(a, b)) { records -> records.also { sent += it } }

                    SyncTestDevice(directory.resolve("joined-$round.db")).use { joined ->
                        joined.startSync(deviceId = 3)
                        exchange.deliver(joined, sent.associateBy { it.record.key }.values.sortedBy { it.sequence })
                        listOf(a, b, joined).forEach { device ->
                            device.library().filter(::isChapterOrProgress) shouldBe listOf(
                                """["chapter","/show","$url",1,0]""",
                                """["progress","/show","","$url",${100 + round},0]""",
                            )
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `a chapter the source drops and lists again has its marks back, and the account keeps them`(): Unit =
        runBlocking {
            val exchange = RecordExchange()
            SyncTestDevice(directory.resolve("a.db")).use { a ->
                SyncTestDevice(directory.resolve("b.db")).use { b ->
                    a.startSync(deviceId = 1)
                    b.startSync(deviceId = 2)
                    a.sql(*SHOW, "UPDATE chapters SET read = 1")
                    val sent = exchange.pushFrom(a).toMutableList()
                    a.sql("DELETE FROM chapters")
                    sent += exchange.pushFrom(a)
                    a.sql(
                        "INSERT INTO chapters(entry_id, url, name, chapter_number) VALUES (1, '/show/1', 'Episode 1', 1)",
                    )
                    sent += exchange.pushFrom(a)
                    exchange.deliver(b, sent.associateBy { it.record.key }.values.sortedBy { it.sequence })

                    listOf(a, b).forEach { device ->
                        device.library().filter { it.startsWith("""["chapter"""") } shouldBe
                            listOf("""["chapter","/show","/show/1",1,0]""")
                    }
                }
            }
        }

    @Test
    fun `a position read at a chapter's old URL before another device's refresh moved it is kept at the new URL`() =
        editsAtOldUrlWhileMoved(readAt = { 2000 })

    @Test
    fun `marks and a position made at a chapter's old URL after another device's refresh moved it go to the new URL`() =
        editsAtOldUrlWhileMoved(readAt = System::currentTimeMillis)

    /**
     * A's refresh moves an episode and its position to a new URL; B, not having heard of it, bookmarks the episode
     * and reads on at the old URL, [readAt]. The records cross: A hears of B's edits before B hears of the move.
     */
    private fun editsAtOldUrlWhileMoved(readAt: () -> Long): Unit = runBlocking {
        val exchange = RecordExchange()
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                a.startSync(deviceId = 1)
                b.startSync(deviceId = 2)
                a.sql(*SHOW)
                exchange.settle(listOf(a, b))

                a.sql(
                    "UPDATE chapters SET url = '/show/e1' WHERE _id = 10",
                    "UPDATE entry_progress_state SET resource_key = '/show/e1'",
                )
                val moved = exchange.pushFrom(a)
                delay(5)
                b.sql(
                    "UPDATE chapters SET bookmark = 1",
                    "UPDATE entry_progress_state SET position = 900, locator_updated_at = ${readAt()}",
                )
                exchange.deliver(a, exchange.pushFrom(b))
                exchange.deliver(b, moved)
                exchange.settle(listOf(a, b))

                b.library().filter(::isChapterOrProgress) shouldBe
                    listOf(
                        """["chapter","/show","/show/e1",0,1]""",
                        """["progress","/show","","/show/e1",900,0]""",
                    )
                a.library() shouldBe b.library()
            }
        }
    }

    private fun isChapterOrProgress(row: String) =
        row.startsWith("""["chapter"""") || row.startsWith("""["progress"""")

    private companion object {
        /** An episode someone started. */
        val SHOW = arrayOf(
            "INSERT INTO source_identities(local_key, id_scheme, external_id) VALUES (-2, 'aniyomi', 777)",
            "INSERT INTO entries(_id, source, url, title, favorite, type) VALUES (1, -2, '/show', 'Show', 1, 'anime')",
            "INSERT INTO chapters(_id, entry_id, url, name, chapter_number) VALUES (10, 1, '/show/1', 'Episode 1', 1)",
            """
            INSERT INTO entry_progress_state(entry_id, chapter_id, resource_key, locator_kind, position, locator_updated_at)
            VALUES (1, 10, '/show/1', 'video', 10, 1000)
            """,
        )
    }
}
