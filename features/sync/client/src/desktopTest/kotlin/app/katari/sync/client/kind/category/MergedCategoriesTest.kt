package app.katari.sync.client.kind.category

import app.katari.sync.client.RecordExchange
import app.katari.sync.client.SyncTestDevice
import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.firstsync.ProfileChoice
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.rows
import app.katari.sync.client.showRows
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.record.SequencedRecord
import app.katari.sync.records.payload.Tombstone
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class MergedCategoriesTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `two categories of one name keep their titles on a device that was away and on one that joins later`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("away.db")).use { away ->
                    SyncingTestDevice(directory.resolve("joining.db")).use { joining ->
                        away.reading("/one")
                        away.join(server, account)
                        val _ = away.sync()
                        joining.reading("/two")
                        joining.join(server, account)
                        val _ = joining.sync()
                        joining.account.answerFirstSync(
                            listOf(ProfileChoice(profileId = 1, accountUuid = "default")),
                        )
                        val _ = joining.sync()
                        // An edit of the category that stays, which reaches the other device with the merge
                        joining.sql("UPDATE categories SET sort = 9 WHERE name = 'Reading'")
                        repeat(2) {
                            val _ = joining.sync()
                            val _ = away.sync()
                        }

                        SyncingTestDevice(directory.resolve("later.db")).use { later ->
                            later.join(server, account)
                            val _ = later.sync()
                            listOf(away, joining, later).forEach { device ->
                                device.titlesOfReading() shouldBe listOf("/one", "/two")
                                device.local.rows("SELECT kind FROM sync_pending") shouldBe emptyList()
                            }
                        }
                    }
                }
            }
        }

    @Test
    fun `a title put in a category merged twice while the device was away moves to the one that stayed`(): Unit =
        runBlocking {
            SyncTestDevice(directory.resolve("away.db")).use { away ->
                val exchange = RecordExchange()
                away.startSync(deviceId = 1)
                away.sql(
                    *showRows("/show"),
                    "INSERT INTO categories(profile_id, name, sort, flags) VALUES (1, 'Reading', 1, 0)",
                )
                val category = exchange.pushFrom(away).map { it.record }.single { it.kind == CategoryKind.name }
                away.sql(
                    """
                    INSERT INTO entries_categories(profile_id, entry_id, category_id)
                    SELECT 1, E._id, C._id FROM entries E, categories C WHERE C.name = 'Reading'
                    """,
                )
                val at = HybridTimestamp(System.currentTimeMillis(), 0, DeviceId(2))
                fun mergedInto(key: String) =
                    RecordState.Deleted(Tombstone(at, replacedBy = key, last = category.payload)).bytes
                // The one between comes last, as the server sends each record as it is now
                val merges = listOf(
                    category.copy(deleted = true, payload = mergedInto("second")),
                    category.copy(key = "third"),
                    category.copy(key = "second", deleted = true, payload = mergedInto("third")),
                )
                exchange.deliver(away, merges.mapIndexed { index, record -> SequencedRecord(10L + index, record) })

                exchange.pushFrom(away).map {
                    it.record
                }.filter { it.kind == CategoryMembershipKind.name && !it.deleted }
                    .map { CategoryMembershipKind.decode(it.payload).categoryKey } shouldBe listOf("third")
            }
        }

    @Test
    fun `a title taken out of categories on a device that signs in again is out where that was not heard of yet`():
        Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("away.db")).use { away ->
                SyncingTestDevice(directory.resolve("leaving.db")).use { leaving ->
                    // Which record of a name stays goes by random keys, so one category would show this half the time
                    away.sql(
                        *showRows("/show"),
                        *(1..6).map {
                            "INSERT INTO categories(profile_id, name, sort, flags) VALUES (1, 'Category $it', $it, 0)"
                        }.toTypedArray(),
                        """
                        INSERT INTO entries_categories(profile_id, entry_id, category_id)
                        SELECT 1, E._id, C._id FROM entries E, categories C WHERE C.name LIKE 'Category %'
                        """,
                    )
                    away.join(server, account)
                    val _ = away.sync()
                    leaving.join(server, account)
                    val _ = leaving.sync()

                    leaving.sql("DELETE FROM entries_categories")
                    val _ = leaving.sync()
                    leaving.account.disconnect()
                    leaving.join(server, account)
                    val _ = leaving.sync()
                    leaving.account.answerFirstSync(listOf(ProfileChoice(profileId = 1, accountUuid = "default")))
                    repeat(2) {
                        val _ = leaving.sync()
                        val _ = away.sync()
                    }
                    listOf(away, leaving).map {
                        it.local.rows("SELECT count(*) FROM entries_categories").single()
                    } shouldBe
                        listOf("0", "0")
                }
            }
        }
    }

    private suspend fun SyncingTestDevice.reading(url: String) = sql(
        *showRows(url),
        "INSERT INTO categories(profile_id, name, sort, flags) VALUES (1, 'Reading', 1, 0)",
        """
        INSERT INTO entries_categories(profile_id, entry_id, category_id)
        SELECT 1, E._id, C._id FROM entries E, categories C WHERE C.name = 'Reading'
        """,
    )

    private suspend fun SyncingTestDevice.titlesOfReading() = local.rows(
        """
        SELECT E.url FROM entries_categories L JOIN entries E ON E._id = L.entry_id
        JOIN categories C ON C._id = L.category_id WHERE C.name = 'Reading' ORDER BY E.url
        """,
    )
}
