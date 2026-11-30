package app.katari.sync.client.account

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.connection.SyncStop
import app.katari.sync.client.firstsync.ProfileChoice
import app.katari.sync.client.firstsync.ProfilePairing
import app.katari.sync.client.firstsync.SettingsWinner
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ServerUseTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a device keeping backups only records and takes nothing, and syncing again merges it by a first sync`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.sql(*showRows("/show", episodes = 2))
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED

                        b.account.stopSyncing() shouldBe AccountCall.Done(Unit)
                        b.sql("UPDATE chapters SET read = 1")
                        b.local.outboxKinds().shouldBeEmpty()
                        a.sql(*showRows("/later", episodes = 1))
                        a.sync() shouldBe SyncOutcome.SYNCED
                        val kept = b.library()
                        b.sync() shouldBe SyncOutcome.IDLE
                        b.library() shouldBe kept
                        a.account.devices().shouldBeInstanceOf<AccountCall.Done<List<AccountDevice>>>().value
                            .single { !it.isThisDevice }.device.backupsOnly shouldBe true

                        b.account.startSyncing() shouldBe AccountCall.Done(true)
                        val proposal = b.account.firstSyncProposal()
                            .shouldBeInstanceOf<AccountCall.Done<List<ProfilePairing>>>().value
                        b.account.answerFirstSync(
                            proposal.map { ProfileChoice(it.profileId, it.pairedWith?.uuid, SettingsWinner.ACCOUNT) },
                        )
                        b.sync() shouldBe SyncOutcome.SYNCED
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.library() shouldBe a.library()
                    }
                }
            }
        }

    @Test
    fun `a device that only keeps backups learns on its next run that it was removed`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED
                    b.account.stopSyncing() shouldBe AccountCall.Done(Unit)

                    val devices = a.account.devices().shouldBeInstanceOf<AccountCall.Done<List<AccountDevice>>>().value
                    a.account.removeDevice(devices.single { !it.isThisDevice }.device.id) shouldBe
                        AccountCall.Done(true)

                    b.sync() shouldBe SyncOutcome.IDLE
                    b.connection.state().let { state ->
                        state.isLinked shouldBe false
                        state.stopped shouldBe SyncStop.REMOVED
                    }
                }
            }
        }
    }
}
