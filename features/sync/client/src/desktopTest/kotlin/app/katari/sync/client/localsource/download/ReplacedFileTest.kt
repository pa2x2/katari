package app.katari.sync.client.localsource.download

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.localsource.SHOW
import app.katari.sync.client.localsource.localShow
import app.katari.sync.client.localsource.syncLocalSource
import app.katari.sync.client.localsource.withLocalDevices
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.records.localtitle.LocalTitleId
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ReplacedFileTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a title is read again once its changed file came, long after the change was heard of`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            listOf(a, b).forEach { device ->
                device.folders.put(SHOW, "Episode 1.mkv", "episode")
                device.folders.put(SHOW, DETAILS, """{"title": "First"}""")
                device.sql(*localShow("Episode 1.mkv"))
                device.syncLocalSource()
                device.sendLocalTitles()
            }
            a.folders.put(SHOW, DETAILS, """{"title": "Second title"}""")
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.local.handler.await { sync_local_sourceQueries.clearNews() }

            b.localDownloads.update(TITLE, DETAILS)

            b.news().shouldNotBeEmpty()
        }
    }

    private suspend fun SyncingTestDevice.news(): List<String> =
        local.handler.awaitList { sync_local_sourceQueries.news() }.map { it.folder }

    private companion object {
        val TITLE = LocalTitleId("anime", SHOW)
        const val DETAILS = "details.json"
    }
}
