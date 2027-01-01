package app.katari.sync.client.status

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.run.SyncRequest
import app.katari.sync.client.showRows
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.util.concurrent.CountDownLatch
import kotlin.time.Duration.Companion.seconds

class StartingRunStatusTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `an edit a run is about to send doesn't show as one left unsent`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                a.sql(*showRows("/show"))
                a.join(server, server.account("reader"))
                a.sync() shouldBe SyncOutcome.SYNCED

                // The run has recorded the edit and hasn't called the server yet
                val networkTold = CountDownLatch(1)
                a.network.beforeAnswer = networkTold::await
                try {
                    a.sql("UPDATE chapters SET read = 1 WHERE url = '/show/1'")
                    a.runs.request(SyncRequest(onlyIfChanged = true))
                    withTimeout(10.seconds) { a.status.status().first { it.unsent > 0 } }
                        .activity.shouldBeInstanceOf<SyncStatus.Activity.Syncing>()
                } finally {
                    networkTold.countDown()
                }
            }
        }
    }
}
