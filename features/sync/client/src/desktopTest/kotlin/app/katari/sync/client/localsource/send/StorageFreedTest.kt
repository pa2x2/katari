package app.katari.sync.client.localsource.send

import app.katari.sync.client.localsource.SHOW
import app.katari.sync.client.localsource.localShow
import app.katari.sync.client.localsource.syncLocalSource
import app.katari.sync.client.localsource.withLocalDevices
import app.katari.sync.client.run.SyncOutcome
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class StorageFreedTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a file the server had no room for goes with the first sync after there is some`(): Unit = runBlocking {
        withLocalDevices(directory) { server, account, a, _ ->
            server.limitStorage(account, server.storedBytes(account) + EPISODE.length / 2)
            a.folders.put(SHOW, "Episode 1.mkv", EPISODE)
            a.sql(*localShow("Episode 1.mkv"))
            a.triggers.start()
            a.syncLocalSource()
            withTimeout(30.seconds) { a.localProgress.held().first { it.isNotEmpty() } }
            server.storedFiles().shouldBeEmpty()

            server.limitStorage(account, null)
            a.sync() shouldBe SyncOutcome.SYNCED
            withTimeout(30.seconds) {
                while (server.storedFiles().isEmpty()) delay(100.milliseconds)
            }
        }
    }

    private companion object {
        val EPISODE = "episode ".repeat(10_000)
    }
}
