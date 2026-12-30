package app.katari.sync.client.localsource.send

import app.katari.sync.client.localsource.SHOW
import app.katari.sync.client.localsource.localShow
import app.katari.sync.client.localsource.syncLocalSource
import app.katari.sync.client.localsource.withLocalDevices
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class LargeTitleSendingTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `files recorded while a title's first ones are sent follow them`(): Unit = runBlocking {
        withLocalDevices(directory) { server, _, a, _ ->
            val episodes = List(FILES) { "Episode ${it + 1}.mkv" }
            episodes.forEach { a.folders.put(SHOW, it, "bytes of $it") }
            a.sql(*localShow(*episodes.toTypedArray()))
            a.triggers.start()
            a.syncLocalSource()

            withTimeout(60.seconds) {
                while (server.storedFiles().size < FILES) delay(100.milliseconds)
            }
        }
    }

    private companion object {
        // More than one batch of a title's check
        const val FILES = 150
    }
}
