package app.katari.sync.client.localsource

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.records.localtitle.LocalTitleId
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class LocalTitleSyncTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `two devices with a folder of the same name share one title with the files of both`(): Unit = runBlocking {
        withLocalDevices(directory) { server, _, a, b ->
            a.folders.put(SHOW, "Episode 1.mkv", "one")
            a.folders.put(SHOW, "Episode 2.mkv", "two")
            b.folders.put(SHOW, "Episode 1.mkv", "another cut of one")
            b.folders.put(SHOW, "Episode 3.mkv", "three")
            a.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            b.sql(*localShow("Episode 1.mkv", "Episode 3.mkv"))
            a.syncLocalSource()
            b.syncLocalSource()

            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.sendLocalTitles()
            a.sync() shouldBe SyncOutcome.SYNCED

            val files = a.serverFiles()
            files.map { it.substringBefore(' ') } shouldBe listOf("Episode-1.mkv", "Episode-2.mkv", "Episode-3.mkv")
            files.filter { it.endsWith("waits") }.shouldBeEmpty()
            b.serverFiles() shouldBe files
            // The first one there stays, and B's own cut of it with B
            files.first() shouldBe "Episode-1.mkv ${"one".length} there"
            server.storedFiles() shouldHaveSize 3
            b.folders.folder(SHOW).resolve("Episode 1.mkv").readText() shouldBe "another cut of one"

            // Looked at again, neither device takes the other's for a change of its own
            b.sendLocalTitles()
            a.sync() shouldBe SyncOutcome.SYNCED
            a.serverFiles() shouldBe files
        }
    }

    @Test
    fun `a folder or file that goes missing deletes nothing on the account`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            a.folders.put(SHOW, "Episode 1.mkv", "one")
            a.folders.put(SHOW, "Episode 2.mkv", "two")
            a.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            a.syncLocalSource()
            b.syncLocalSource()
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            val files = b.serverFiles()
            files shouldHaveSize 2

            // An ejected card, then a card with one file less
            a.folders.folder(SHOW).renameTo(directory.resolve("away")) shouldBe true
            a.sendLocalTitles()
            directory.resolve("away").renameTo(a.folders.folder(SHOW)) shouldBe true
            a.folders.folder(SHOW).resolve("Episode 2.mkv").delete() shouldBe true
            a.sendLocalTitles()

            b.sync() shouldBe SyncOutcome.SYNCED
            b.serverFiles() shouldBe files
        }
    }

    @Test
    fun `what was read before the local source synced joins once both devices sync it`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            a.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            b.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            a.sql("UPDATE chapters SET read = 1 WHERE url LIKE '%1.mkv'")
            a.syncLocalSource()
            a.sync() shouldBe SyncOutcome.SYNCED

            // Stored here, though nothing of it shows while the local source is off
            b.sync() shouldBe SyncOutcome.SYNCED
            b.sql("UPDATE chapters SET read = 1 WHERE url LIKE '%2.mkv'")
            b.sync() shouldBe SyncOutcome.SYNCED
            b.readEpisodes() shouldBe listOf("Episode 2.mkv")
            a.sync() shouldBe SyncOutcome.SYNCED
            a.readEpisodes() shouldBe listOf("Episode 1.mkv")

            b.syncLocalSource()
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.readEpisodes() shouldBe listOf("Episode 1.mkv", "Episode 2.mkv")
            b.readEpisodes() shouldBe listOf("Episode 1.mkv", "Episode 2.mkv")
        }
    }

    @Test
    fun `nothing of a local title reaches the account while the local source doesn't sync`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            a.sql(*localShow("Episode 1.mkv"))
            a.sql(
                "INSERT INTO activity_sessions(session_id, entry_id, started_at, ended_at, duration) " +
                    "SELECT 'evening', _id, 1000, 61000, 60000 FROM entries",
                "INSERT INTO activity_segments" +
                    "(session_id, chapter_id, local_date, time_zone_id, started_at, ended_at, duration) " +
                    "SELECT 'evening', _id, '2026-12-01', 'UTC', 1000, 61000, 60000 FROM chapters",
            )
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED

            // Which holds whatever comes of a part it doesn't sync
            b.local.rows("SELECT kind FROM sync_pending").shouldBeEmpty()
        }
    }

    @Test
    fun `a title taken off the server stays off until it is kept there again`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            a.folders.put(SHOW, "Episode 1.mkv", "one")
            a.sql(*localShow("Episode 1.mkv"))
            a.syncLocalSource()
            b.syncLocalSource()
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.serverFiles() shouldHaveSize 1

            val title = LocalTitleId(EntryType.ANIME, SHOW)
            a.titleChoices.keepHere(title)
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.serverFiles().shouldBeEmpty()

            a.titleChoices.keepOnServer(title)
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.serverFiles() shouldBe listOf("Episode-1.mkv ${"one".length} there")
        }
    }

    /** The title's files on the account as this device knows them, and whether they are there or still being sent. */
    private suspend fun SyncingTestDevice.serverFiles(): List<String> = local.rows(
        """
        SELECT replace(path, ' ', '-') || ' ' || size || iif(sender IS NULL, ' there', ' waits')
        FROM sync_local_source_files ORDER BY path
        """,
    )

    private suspend fun SyncingTestDevice.readEpisodes(): List<String> =
        local.rows("SELECT name FROM chapters WHERE read = 1 ORDER BY name")
}
