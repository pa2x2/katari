package app.katari.sync.client.file.transfer

import app.katari.sync.client.CallCutter
import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.TestSyncServer
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.client.showRows
import app.katari.sync.client.status.SyncStatus
import app.katari.sync.protocol.http.SyncHttp
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.longs.shouldBeLessThanOrEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.random.Random

class FileUploadsTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a cover waiting for Wi-Fi holds back only the record naming it`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                SyncingTestDevice(directory.resolve("b.db")).use { b ->
                    a.sql(*showRows("/one"), *showRows("/two"))
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED

                    a.network.onWifi(false)
                    val cover = "cover".toByteArray()
                    a.local.setCustomCover("/one", cover)
                    a.sql("UPDATE chapters SET read = 1 WHERE url = '/two/1'")
                    a.sync() shouldBe SyncOutcome.SYNCED
                    a.local.pending.count() shouldBe 1
                    a.status.status().first().files.waitingForWifi shouldBe true

                    b.sync() shouldBe SyncOutcome.SYNCED
                    b.library() shouldContain """["chapter","/two","/two/1",1,0]"""
                    b.local.customCover("/one").shouldBeNull()

                    a.network.onWifi(true)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    a.local.pending.count() shouldBe 0
                    b.sync() shouldBe SyncOutcome.SYNCED
                    b.local.customCover("/one") shouldBe cover
                }
            }
        }
    }

    @Test
    fun `a cover the server refuses as too large holds back no record and isn't uploaded again on every sync`(): Unit =
        runBlocking {
            TestSyncServer(directory, maxFileBytes = 1024).use { server ->
                val account = server.account("reader")
                val cutter = CallCutter()
                SyncingTestDevice(directory.resolve("a.db"), cutter.client).use { a ->
                    SyncingTestDevice(directory.resolve("b.db")).use { b ->
                        a.sql(*showRows("/show"))
                        a.join(server, account)
                        a.sync() shouldBe SyncOutcome.SYNCED
                        b.join(server, account)
                        b.sync() shouldBe SyncOutcome.SYNCED

                        a.local.setCustomCover("/show", ByteArray(4096) { it.toByte() })
                        a.sync() shouldBe SyncOutcome.SYNCED
                        a.local.pending.count() shouldBe 0
                        a.status.status().first().files.refusedAsTooLarge shouldBe 1
                        a.sync() shouldBe SyncOutcome.SYNCED
                        cutter.uploads.get() shouldBe 1

                        // The record naming the cover came, without it
                        b.sync() shouldBe SyncOutcome.SYNCED
                        b.status.status().first().files.missingOnServer shouldBe 1
                    }
                }
            }
        }

    @Test
    fun `a server without an upload limit takes files and still takes compressed requests`(): Unit = runBlocking {
        TestSyncServer(directory, maxFileBytes = 0).use { server ->
            val account = server.account("reader")
            SyncingTestDevice(directory.resolve("a.db")).use { a ->
                // Enough records that the device compresses the request carrying them
                a.sql(*showRows("/show", episodes = 100))
                a.local.setCustomCover("/show", ByteArray(4096) { it.toByte() })
                a.join(server, account)
                a.sync() shouldBe SyncOutcome.SYNCED
                a.local.pending.count() shouldBe 0
                server.storedFiles() shouldHaveSize 1
            }
        }
    }

    @Test
    fun `an upload and a download cut off midway carry on from where they got to`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            val up = CallCutter()
            val down = CallCutter()
            SyncingTestDevice(directory.resolve("a.db"), up.client).use { a ->
                SyncingTestDevice(directory.resolve("b.db"), down.client).use { b ->
                    a.sql(*showRows("/show"))
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    b.join(server, account)
                    b.sync() shouldBe SyncOutcome.SYNCED

                    // Three parts, of which only the first arrives
                    val cover = Random(1).nextBytes(20 * 1024 * 1024)
                    a.local.setCustomCover("/show", cover)
                    up.partsBeforeCut = 1
                    a.sync() shouldBe SyncOutcome.UNREACHABLE
                    server.storedFiles() shouldBe emptyList()

                    up.uploadedBytes.set(0)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    up.uploadedBytes.get() shouldBeLessThanOrEqual cover.size - SyncHttp.MAX_PART_BYTES
                    server.storedFiles() shouldHaveSize 1

                    down.cutNextDownload = true
                    b.sync() shouldBe SyncOutcome.UNFINISHED
                    b.local.customCover("/show").shouldBeNull()
                    b.sync() shouldBe SyncOutcome.SYNCED
                    b.local.customCover("/show") shouldBe cover
                    down.downloadedBytes.get() shouldBe cover.size
                }
            }
        }
    }

    @Test
    fun `a file larger than a proxy lets through gets to the server in parts it takes`(): Unit = runBlocking {
        TestSyncServer(directory).use { server ->
            val account = server.account("reader")
            val cutter = CallCutter()
            SyncingTestDevice(directory.resolve("a.db"), cutter.client).use { a ->
                a.sql(*showRows("/show"))
                a.join(server, account)
                cutter.proxyTakes = 1024 * 1024
                a.local.setCustomCover("/show", Random(1).nextBytes(3 * 1024 * 1024))
                a.sync() shouldBe SyncOutcome.SYNCED
                a.status.status().first().files shouldBe SyncStatus.Files.NONE
                server.storedFiles() shouldHaveSize 1
            }
        }
    }

    @Test
    fun `a file the account has no room for holds back no record and goes once an admin makes room`(): Unit =
        runBlocking {
            TestSyncServer(directory).use { server ->
                val account = server.account("reader")
                SyncingTestDevice(directory.resolve("a.db")).use { a ->
                    a.sql(*showRows("/one"), *showRows("/two"))
                    a.join(server, account)
                    a.sync() shouldBe SyncOutcome.SYNCED

                    server.limitStorage(account, server.storedBytes(account) + 60_000)
                    a.local.setCustomCover("/one", Random(1).nextBytes(40_000))
                    a.local.setCustomCover("/two", Random(2).nextBytes(40_000))
                    a.sync() shouldBe SyncOutcome.SYNCED
                    a.local.pending.count() shouldBe 0
                    server.storedFiles() shouldHaveSize 1
                    a.status.status().first().files.waitingForRoom shouldBe 1

                    server.limitStorage(account, null)
                    a.sync() shouldBe SyncOutcome.SYNCED
                    server.storedFiles() shouldHaveSize 2
                    a.status.status().first().files shouldBe SyncStatus.Files.NONE
                }
            }
        }
}
