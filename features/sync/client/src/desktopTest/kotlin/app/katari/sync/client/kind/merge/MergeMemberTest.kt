package app.katari.sync.client.kind.merge

import app.katari.sync.client.RecordExchange
import app.katari.sync.client.SyncTestDevice
import app.katari.sync.client.rows
import app.katari.sync.protocol.record.SequencedRecord
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Merges the person made, as they arrive on another device. */
class MergeMemberTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a merge arrives whole, whichever title is its main one and in whichever order its records come`(): Unit =
        runBlocking {
            val orders = listOf<(List<SequencedRecord>) -> List<SequencedRecord>>(
                { it },
                { it.reversed() },
                { it.drop(1) + it.take(1) },
            )
            listOf("/a", "/b", "/c").forEach { main ->
                orders.forEach { order ->
                    listOf(true, false).forEach { onePerPage ->
                        withDevices { a, b, exchange ->
                            a.merge(main, "/a", "/b", "/c")
                            exchange.settle(listOf(a, b), onePerPage, order)
                            b.merges() shouldBe listOf("$main: /a /b /c")
                        }
                    }
                }
            }
        }

    @Test
    fun `devices that changed one merge while apart end with the same merge, every title in it`(): Unit = runBlocking {
        withDevices { a, b, exchange ->
            a.merge("/a", "/a", "/b")
            exchange.settle(listOf(a, b))

            // One makes another title the main one, the other then adds a title under the old one
            a.merge("/b", "/b", "/a")
            Thread.sleep(5)
            b.merge("/a", "/a", "/c", "/b")
            exchange.settle(listOf(a, b))

            // Each title keeps the position it was last moved to, and /c was moved to /a's after it
            a.merges() shouldBe listOf("/b: /c /a /b")
            b.merges() shouldBe a.merges()
        }
    }

    @Test
    fun `a title added elsewhere to a merge that was undone after it stands alone on both devices`(): Unit =
        runBlocking {
            withDevices { a, b, exchange ->
                a.merge("/a", "/a", "/b")
                exchange.settle(listOf(a, b))

                b.merge("/a", "/a", "/b", "/c")
                Thread.sleep(5)
                a.unmerge()
                exchange.settle(listOf(a, b))

                a.merges() shouldBe emptyList()
                b.merges() shouldBe emptyList()
            }
        }

    @Test
    fun `a merge changed elsewhere and then undone here is undone there too`(): Unit = runBlocking {
        withDevices { a, b, exchange ->
            a.merge("/a", "/a", "/b", "/c")
            exchange.settle(listOf(a, b))
            // Brings one title's record, though the rows of the others are written again too
            a.sql("DELETE FROM merged_entries WHERE entry_id = (SELECT _id FROM entries WHERE url = '/b')")
            exchange.settle(listOf(a, b))

            b.unmerge()
            exchange.settle(listOf(a, b))

            a.merges() shouldBe emptyList()
            b.merges() shouldBe emptyList()
        }
    }

    @Test
    fun `an update puts back the titles an earlier version lost, and takes none from the other device`(): Unit =
        runBlocking {
            withDevices { a, b, exchange ->
                a.merge("/b", "/a", "/b", "/c")
                exchange.settle(listOf(a, b))
                b.loseMember("/a")

                MergeRepair(b.handler, b.writing).repair()
                exchange.settle(listOf(a, b))

                b.merges() shouldBe listOf("/b: /a /b /c")
                a.merges() shouldBe listOf("/b: /a /b /c")
            }
        }

    @Test
    fun `a title that never syncs keeps its place in a merge changed elsewhere`(): Unit = runBlocking {
        withDevices { a, b, exchange ->
            b.sql("INSERT INTO entries(source, url, title, favorite, type) VALUES (0, '/local', 'Local', 1, 'anime')")
            b.merge("/a", "/a", "/local", "/b")
            exchange.settle(listOf(a, b))
            a.merges() shouldBe listOf("/a: /a /b")

            a.merge("/b", "/b", "/a")
            exchange.settle(listOf(a, b))

            b.merges() shouldBe listOf("/b: /b /a /local")
        }
    }

    @Test
    fun `the other device knows which title to give its name back when it splits the merge`(): Unit = runBlocking {
        withDevices { a, b, exchange ->
            a.merge("/b", "/a", "/b")
            a.swapMainTitleWith("/a")
            exchange.settle(listOf(a, b))
            b.swapped() shouldBe listOf("/b: /a")

            b.merge("/b", "/a", "/b", "/c")
            b.swapMainTitleWith("/a")
            exchange.settle(listOf(a, b))
            a.swapped() shouldBe listOf("/b: /a")
        }
    }

    private suspend fun SyncTestDevice.swapMainTitleWith(url: String) = sql(
        """
        UPDATE merged_entries SET swapped_entry_id = (SELECT _id FROM entries WHERE url = '$url')
        WHERE entry_id = target_entry_id
        """,
    )

    private suspend fun SyncTestDevice.swapped(): List<String> = rows(
        """
        SELECT T.url || ': ' || S.url
        FROM merged_entries M JOIN entries T ON T._id = M.entry_id JOIN entries S ON S._id = M.swapped_entry_id
        """,
    )

    /** Devices A and B with the titles /a, /b and /c in the Library on both. */
    private suspend fun withDevices(test: suspend (SyncTestDevice, SyncTestDevice, RecordExchange) -> Unit) {
        val exchange = RecordExchange()
        val folder = directory.resolve("${directory.list()!!.size}").apply { mkdir() }
        SyncTestDevice(folder.resolve("a.db")).use { a ->
            SyncTestDevice(folder.resolve("b.db")).use { b ->
                a.startSync(deviceId = 1)
                b.startSync(deviceId = 2)
                a.sql(
                    "INSERT INTO source_identities(local_key, id_scheme, external_id) VALUES (-2, 'aniyomi', 777)",
                    """
                    INSERT INTO entries(source, url, title, favorite, type)
                    VALUES (-2, '/a', 'A', 1, 'anime'), (-2, '/b', 'B', 1, 'anime'), (-2, '/c', 'C', 1, 'anime')
                    """,
                )
                exchange.settle(listOf(a, b))
                test(a, b, exchange)
            }
        }
    }

    /** Saves a merge as the app does: the old rows of its titles go, and all of its titles are written in order. */
    private suspend fun SyncTestDevice.merge(main: String, vararg titles: String) {
        unmerge()
        titles.forEachIndexed { position, url ->
            sql(
                """
                INSERT INTO merged_entries(target_entry_id, entry_id, position)
                SELECT (SELECT _id FROM entries WHERE url = '$main'), _id, $position FROM entries WHERE url = '$url'
                """,
            )
        }
    }

    private suspend fun SyncTestDevice.unmerge() = sql("DELETE FROM merged_entries")

    /** What the lost member's place being taken by another's left: its row gone, and nothing captured of it. */
    private suspend fun SyncTestDevice.loseMember(url: String) {
        drainAll()
        sql("DELETE FROM merged_entries WHERE entry_id = (SELECT _id FROM entries WHERE url = '$url')")
        clearOutbox()
    }

    private suspend fun SyncTestDevice.merges(): List<String> = rows(
        """
        SELECT T.url || ': ' || group_concat(E.url, ' ' ORDER BY M.position)
        FROM merged_entries M JOIN entries E ON E._id = M.entry_id JOIN entries T ON T._id = M.target_entry_id
        GROUP BY M.target_entry_id ORDER BY T.url
        """,
    )
}
