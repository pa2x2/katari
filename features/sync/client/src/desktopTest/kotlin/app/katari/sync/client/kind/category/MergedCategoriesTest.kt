package app.katari.sync.client.kind.category

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.firstsync.ProfileChoice
import app.katari.sync.client.rows
import app.katari.sync.client.showRows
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
