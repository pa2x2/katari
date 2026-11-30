package app.katari.sync.client.trigger

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.run.SyncOutcome
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.seconds

class LiveUpdatesNotWorkingTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a server that can't be reached for a while isn't taken for one whose live updates don't get through`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("phone.db")).use { phone ->
                    phone.join(server, account)
                    phone.sync() shouldBe SyncOutcome.SYNCED
                    phone.triggers.start()
                    phone.triggers.appOpened()
                    withTimeout(10.seconds) { phone.live.states.first { it == LiveUpdatesState.OPEN } }

                    val seen = mutableListOf<LiveUpdatesState>()
                    val watching = launch { phone.live.states.toList(seen) }
                    server.goAway()
                    // Long enough for the channel to be opened again twice after the first try, each failing
                    delay(8.seconds)
                    server.comeBack()
                    watching.cancel()
                    seen shouldNotContain LiveUpdatesState.NOT_WORKING
                }
            }
        }
}
