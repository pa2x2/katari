package app.katari.sync.client.run

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.showRows
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class DisabledAccountTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a device whose account is disabled keeps its sign-in and syncs again once the account is enabled`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED

                    server.setDisabled(account, true)
                    a.sync() shouldBe SyncOutcome.IDLE
                    a.connection.state().stopped shouldBe SyncStop.ACCOUNT_DISABLED
                    a.connection.state().isLinked shouldBe true

                    a.sql(*showRows("/show", episodes = 2))
                    server.setDisabled(account, false)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    a.connection.state().stopped shouldBe null
                    a.local.pending.count() shouldBe 0
                }
            }
        }
}
