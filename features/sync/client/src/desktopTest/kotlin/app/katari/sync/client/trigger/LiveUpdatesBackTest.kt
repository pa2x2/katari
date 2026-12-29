package app.katari.sync.client.trigger

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.run.SyncOutcome
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.seconds

class LiveUpdatesBackTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `the live channel opens as soon as a run finds the server back`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("phone.db")).use { phone ->
                phone.join(server, account)
                phone.sync() shouldBe SyncOutcome.SYNCED
                phone.triggers.start()
                phone.triggers.appOpened()
                withTimeout(10.seconds) { phone.live.states.first { it == LiveUpdatesState.OPEN } }

                server.goAway()
                // Opened again after 2, 4 and 8 seconds, and the next time only 16 seconds later
                delay(15.seconds)
                server.comeBack()
                phone.sync() shouldBe SyncOutcome.SYNCED
                withTimeout(4.seconds) { phone.live.states.first { it == LiveUpdatesState.OPEN } }
            }
        }
    }
}
