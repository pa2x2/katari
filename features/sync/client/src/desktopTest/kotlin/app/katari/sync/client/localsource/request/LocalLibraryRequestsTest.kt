package app.katari.sync.client.localsource.request

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.kind.localtitle.LocalLibraryRequestKind
import app.katari.sync.client.localsource.SHOW
import app.katari.sync.client.localsource.localShow
import app.katari.sync.client.localsource.syncLocalSource
import app.katari.sync.client.localsource.withLocalDevices
import app.katari.sync.client.run.SyncOutcome
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.LibraryRequest
import app.katari.sync.records.localtitle.LibraryRequestPayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class LocalLibraryRequestsTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a device does what it alone is asked once, and what that was changed to meanwhile`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            a.folders.put(SHOW, "Episode 1.mkv", "one")
            a.sql(*localShow("Episode 1.mkv"))
            a.syncLocalSource()
            b.syncLocalSource()
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            val asked = b.deviceId()
            b.onJoining = { b.ask(asked, inLibrary = false) }

            a.ask(asked, inLibrary = true)
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            repeat(2) {
                val following = listOf(a, b).map { launch { it.libraryRequests.follow() } }
                withTimeout(10.seconds) { while (b.requests().isNotEmpty()) delay(20.milliseconds) }
                following.forEach { it.cancel() }
            }

            b.libraryChanges shouldContainExactly listOf("+$SHOW", "-$SHOW")
            a.libraryChanges.shouldBeEmpty()
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            a.requests().shouldBeEmpty()
        }
    }

    /** As the server's page asks [device]. */
    private suspend fun SyncingTestDevice.ask(device: DeviceId, inLibrary: Boolean) = local.writing.write { session ->
        val request = Stamped(LibraryRequest(inLibrary), session.newEdit())
        val payload = LibraryRequestPayload(TITLE.type, TITLE.folder, device, request)
        session.change(LocalLibraryRequestKind, LocalTitleRecords.libraryRequestKey(TITLE, device), payload)
    }

    private suspend fun SyncingTestDevice.requests() = local.handler.await { libraryRequests() }

    private companion object {
        val TITLE = LocalTitleId(EntryType.ANIME, SHOW)
    }
}
