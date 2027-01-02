package app.katari.sync.client.kind.category

import app.cash.sqldelight.async.coroutines.awaitAsList
import app.katari.sync.client.RecordExchange
import app.katari.sync.client.SyncTestDevice
import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.firstsync.ProfileChoice
import app.katari.sync.client.merge.RecordState
import app.katari.sync.client.record.SyncedKind
import app.katari.sync.client.rows
import app.katari.sync.client.showRows
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.protocol.record.SequencedRecord
import app.katari.sync.records.payload.Tombstone
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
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

    @Test
    fun `update rules and titles of categories an earlier version merged stay, and still sync, once repaired`():
        Unit = runBlocking {
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                val exchange = mergedByEarlierVersion(a, b)

                // The other device hears of the repair before it runs its own
                MergedCategoryRepair(a.handler, a.writing).repair()
                exchange.settle(listOf(a, b))
                MergedCategoryRepair(b.handler, b.writing).repair()
                exchange.settle(listOf(a, b))
                listOf(a, b).forEach { device ->
                    device.switchedOff() shouldBe CATEGORIES
                    device.linked() shouldBe CATEGORIES
                }

                a.sql("DELETE FROM category_update_rules", "DELETE FROM entries_categories")
                exchange.settle(listOf(a, b))
                b.switchedOff() shouldBe emptyList()
                b.linked() shouldBe emptyList()
            }
        }
    }

    @Test
    fun `update rules an earlier repair lost come back, and titles it cut off sync again`(): Unit = runBlocking {
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                val exchange = RecordExchange()
                sameCategories(exchange, a, b)
                // As seen on a device that had heard of another one's repair
                a.handler.await(inTransaction = true) {
                    sync_stateQueries.setEnabled(false)
                    category_update_rulesQueries.getByProfile(1).awaitAsList()
                        .forEach { category_update_rulesQueries.delete(1, it.category_id) }
                    listOf(CategoryMembershipKind, CategoryUpdateRulesKind).forEach { kind ->
                        sync_recordsQueries.byKind(kind.name).awaitAsList()
                            .forEach { sync_recordsQueries.setLocalRef(localRef = null, recordKey = it.record_key) }
                    }
                    sync_stateQueries.setEnabled(true)
                }

                MergedCategoryRepair(a.handler, a.writing).repair()
                a.switchedOff() shouldBe CATEGORIES
                a.sql("DELETE FROM entries_categories")
                exchange.settle(listOf(a, b))
                b.switchedOff() shouldBe CATEGORIES
                b.linked() shouldBe emptyList()
            }
        }
    }

    @Test
    fun `a category switched on by a device that had not heard of its merge is on everywhere`(): Unit = runBlocking {
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                val exchange = RecordExchange()
                a.startSync(deviceId = 1)
                b.startSync(deviceId = 2)
                a.categories()
                b.categories()
                val first = exchange.pushFrom(a)
                delay(5)
                a.sql("DELETE FROM category_update_rules")
                exchange.deliver(b, first)
                exchange.settle(listOf(a, b))

                listOf(a, b).map { it.switchedOff() } shouldBe listOf(emptyList(), emptyList())
            }
        }
    }

    /** Two devices that each made the same categories, all switched off and holding the title, merged by name. */
    private suspend fun sameCategories(exchange: RecordExchange, vararg devices: SyncTestDevice) {
        devices.forEachIndexed { index, device ->
            device.startSync(deviceId = index + 1L)
            device.categories()
        }
        exchange.settle(devices.toList())
    }

    /**
     * [sameCategories] as versions that recorded nothing anew left them: both records of every link and rule live, the
     * row held by the one under the category that went.
     */
    private suspend fun mergedByEarlierVersion(vararg devices: SyncTestDevice): RecordExchange {
        val exchange = RecordExchange()
        sameCategories(exchange, *devices)
        devices.forEach { device ->
            device.handler.await(inTransaction = true) {
                suspend fun <P : Any> undo(kind: SyncedKind<P>, keptCategoryIn: (P) -> String) {
                    val records = sync_recordsQueries.byKind(kind.name).awaitAsList()
                    records.filter { it.deleted }.forEach { gone ->
                        val last = (RecordState.of(true, gone.payload) as RecordState.Deleted).tombstone.last
                        val keptCategory = categoryMergedInto(keptCategoryIn(kind.decode(last)))
                        val kept = records.single {
                            !it.deleted && keptCategoryIn(kind.decode(it.payload)) == keptCategory
                        }
                        sync_recordsQueries.setLocalRef(localRef = null, recordKey = kept.record_key)
                        sync_recordsQueries.storeMerged(
                            recordKey = gone.record_key,
                            kind = kind.name,
                            localRef = kept.local_ref,
                            kindVersion = kind.version.toLong(),
                            payload = last,
                            deleted = false,
                            basedOn = gone.based_on,
                            changeId = null,
                            basePayload = last,
                            recordGroup = gone.record_group,
                        )
                    }
                }
                undo(CategoryMembershipKind) { it.categoryKey }
                undo(CategoryUpdateRulesKind) { it.categoryKey }
            }
        }
        return exchange
    }

    // Which record of a name stays goes by random keys, so each device keeps some of several
    private suspend fun SyncTestDevice.categories() = sql(
        *showRows("/show"),
        *CATEGORIES.map {
            "INSERT INTO categories(profile_id, name, sort, flags) VALUES (1, '$it', 1, 0)"
        }.toTypedArray(),
        """
        INSERT INTO category_update_rules(profile_id, category_id, auto_update)
        SELECT 1, _id, 0 FROM categories WHERE _id != 0
        """,
        """
        INSERT INTO entries_categories(profile_id, entry_id, category_id)
        SELECT 1, E._id, C._id FROM entries E, categories C WHERE C._id != 0
        """,
    )

    private suspend fun SyncTestDevice.switchedOff() = rows(
        """
        SELECT C.name FROM category_update_rules R JOIN categories C ON C._id = R.category_id
        WHERE NOT R.auto_update ORDER BY C.name
        """,
    )

    private suspend fun SyncTestDevice.linked() = rows(
        "SELECT C.name FROM entries_categories L JOIN categories C ON C._id = L.category_id ORDER BY C.name",
    )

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

    private companion object {
        val CATEGORIES = (1..6).map { "Category $it" }
    }
}
