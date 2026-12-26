package app.katari.sync.client.localsource

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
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
        withDevices { server, a, b ->
            a.folders.put(SHOW, "Episode 1.mkv", "one")
            a.folders.put(SHOW, "Episode 2.mkv", "two")
            b.folders.put(SHOW, "Episode 1.mkv", "another cut of one")
            b.folders.put(SHOW, "Episode 3.mkv", "three")
            a.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            b.sql(*localShow("Episode 1.mkv", "Episode 3.mkv"))
            a.turnOn()
            b.turnOn()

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
        withDevices { _, a, b ->
            a.folders.put(SHOW, "Episode 1.mkv", "one")
            a.folders.put(SHOW, "Episode 2.mkv", "two")
            a.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            a.turnOn()
            b.turnOn()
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
        withDevices { _, a, b ->
            a.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            b.sql(*localShow("Episode 1.mkv", "Episode 2.mkv"))
            a.sql("UPDATE chapters SET read = 1 WHERE url LIKE '%1.mkv'")
            a.turnOn()
            a.sync() shouldBe SyncOutcome.SYNCED

            // Stored here, though nothing of it shows while the local source is off
            b.sync() shouldBe SyncOutcome.SYNCED
            b.sql("UPDATE chapters SET read = 1 WHERE url LIKE '%2.mkv'")
            b.sync() shouldBe SyncOutcome.SYNCED
            b.readEpisodes() shouldBe listOf("Episode 2.mkv")
            a.sync() shouldBe SyncOutcome.SYNCED
            a.readEpisodes() shouldBe listOf("Episode 1.mkv")

            b.turnOn()
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.readEpisodes() shouldBe listOf("Episode 1.mkv", "Episode 2.mkv")
            b.readEpisodes() shouldBe listOf("Episode 1.mkv", "Episode 2.mkv")
        }
    }

    @Test
    fun `a title taken off the server stays off until it is kept there again`(): Unit = runBlocking {
        withDevices { _, a, b ->
            a.folders.put(SHOW, "Episode 1.mkv", "one")
            a.sql(*localShow("Episode 1.mkv"))
            a.turnOn()
            b.turnOn()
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

    private suspend fun withDevices(
        test: suspend (TestSyncServer, a: SyncingTestDevice, b: SyncingTestDevice) -> Unit,
    ) {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED
                    test(server, a, b)
                }
            }
        }
    }

    private suspend fun SyncingTestDevice.turnOn() = choiceChanges.syncData(DataGroup.LOCAL_SOURCE, on = true)

    /** The title's files on the account as this device knows them, and whether they are there or still being sent. */
    private suspend fun SyncingTestDevice.serverFiles(): List<String> = local.rows(
        """
        SELECT replace(path, ' ', '-') || ' ' || size || iif(sender IS NULL, ' there', ' waits')
        FROM sync_local_source_files ORDER BY path
        """,
    )

    private suspend fun SyncingTestDevice.readEpisodes(): List<String> =
        local.rows("SELECT name FROM chapters WHERE read = 1 ORDER BY name")

    /** A title of the local source in the library, with [episodes] as its folder lists them. */
    private fun localShow(vararg episodes: String): Array<String> = arrayOf(
        "INSERT INTO entries(source, url, title, favorite, type) VALUES (0, '$SHOW', '$SHOW', 1, 'anime')",
        *episodes.map { episode ->
            "INSERT INTO chapters(entry_id, url, name) SELECT _id, '$SHOW/$episode', '$episode' FROM entries"
        }.toTypedArray(),
    )

    private companion object {
        const val SHOW = "Show"
    }
}
