package app.katari.sync.client.kind.entry

import app.katari.sync.client.RecordExchange
import app.katari.sync.client.SyncTestDevice
import app.katari.sync.client.rows
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** A show its source merges from seasons, arriving on a device that hasn't refreshed it. */
class EntrySourceMergeTest {

    @TempDir
    lateinit var directory: File

    /**
     * Which titles a source merges never synced, so a show added on one device arrived on another as the show, with no
     * episodes of its own, beside each of its seasons until that device refreshed it.
     */
    @Test
    fun `a show added on one device arrives on another with its seasons inside it`(): Unit = runBlocking {
        val exchange = RecordExchange()
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                a.startSync(deviceId = 1)
                b.startSync(deviceId = 2)
                a.showWithSeasons()

                a.sql("UPDATE entries SET favorite = 1")
                exchange.settle(listOf(a, b))

                b.showMembers() shouldBe listOf("/show", "/season-1", "/season-2")
                b.rows("SELECT url FROM entries WHERE merged_by_source = 1") shouldBe listOf("/show")
            }
        }
    }

    /**
     * The show's record from outside the Library left its season list there and the seasons out, and that list was
     * then taken for this device's own refresh, so the show joining the Library left its seasons beside it.
     */
    @Test
    fun `a show that arrived outside the Library takes its seasons in when it joins`(): Unit = runBlocking {
        val exchange = RecordExchange()
        SyncTestDevice(directory.resolve("a.db")).use { a ->
            SyncTestDevice(directory.resolve("b.db")).use { b ->
                a.startSync(deviceId = 1)
                b.startSync(deviceId = 2)
                a.showWithSeasons()
                a.sql("UPDATE entries SET viewer = 3 WHERE url = '/show'")
                exchange.settle(listOf(a, b))

                a.sql("UPDATE entries SET favorite = 1")
                exchange.settle(listOf(a, b))

                b.showMembers() shouldBe listOf("/show", "/season-1", "/season-2")
            }
        }
    }

    /** A show outside the Library, merged by its source from two seasons, as a refresh on this device leaves it. */
    private suspend fun SyncTestDevice.showWithSeasons() = sql(
        "INSERT INTO source_identities(local_key, id_scheme, external_id) VALUES (-2, 'aniyomi', 777)",
        """
        INSERT INTO entries(source, url, title, favorite, type, merged_by_source)
        VALUES (-2, '/show', 'Show', 0, 'anime', 1), (-2, '/season-1', 'Season 1', 0, 'anime', 0),
            (-2, '/season-2', 'Season 2', 0, 'anime', 0)
        """,
        """
        INSERT INTO source_merge_listings(profile_id, root_entry_id, entry_id, position)
        SELECT 1, (SELECT _id FROM entries WHERE url = '/show'), _id, _id
        FROM entries WHERE url IN ('/season-1', '/season-2')
        """,
        """
        INSERT INTO merged_entries(target_entry_id, entry_id, position)
        SELECT (SELECT _id FROM entries WHERE url = '/show'), _id, _id - 1 FROM entries
        """,
    )

    private suspend fun SyncTestDevice.showMembers() = rows(
        """
        SELECT E.url
        FROM merged_entries M JOIN entries E ON E._id = M.entry_id
        WHERE M.target_entry_id = (SELECT _id FROM entries WHERE url = '/show')
        ORDER BY M.position
        """,
    )
}
