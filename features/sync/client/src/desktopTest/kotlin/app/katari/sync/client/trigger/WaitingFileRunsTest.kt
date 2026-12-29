package app.katari.sync.client.trigger

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import io.kotest.matchers.ints.shouldBeLessThanOrEqual
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.seconds

class WaitingFileRunsTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a change whose cover waits for Wi-Fi does not keep sync running`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                a.sql(*showRows("/one"), *showRows("/two"))
                a.join(server, account)
                a.sync() shouldBe SyncOutcome.SYNCED
                a.network.onWifi(false)
                a.triggers.start()
                // Only changes made once it listens start a run
                delay(1.seconds)

                var runs = 0
                val counting = launch { a.runs.ends.collect { runs++ } }
                a.local.setCustomCover("/one", "cover".toByteArray())
                a.sql("UPDATE chapters SET read = 1 WHERE url = '/two/1'")
                a.local.driver.notifyListeners("chapters", "sync_outbox")
                // Each run would start the next one, two seconds later
                delay(9.seconds)
                counting.cancel()

                a.local.pending.count() shouldBeGreaterThan 0
                runs shouldBeLessThanOrEqual 2
            }
        }
    }
}
