package app.katari.sync.client.localsource.download

import app.katari.sync.client.localsource.SHOW
import app.katari.sync.client.localsource.localShow
import app.katari.sync.client.localsource.syncLocalSource
import app.katari.sync.client.localsource.withLocalDevices
import app.katari.sync.client.run.SyncOutcome
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.source.local.server.LocalTitleKey
import java.io.File

class DownloadsAtOnceTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a file comes whole while another one with the same content comes`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            val episodes = arrayOf("Episode 1.mkv", "Episode 2.mkv")
            episodes.forEach { a.folders.put(SHOW, it, "the same") }
            a.sql(*localShow(*episodes))
            a.syncLocalSource()
            b.syncLocalSource()
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED

            var isAlone = true
            b.localDownloads.download(TITLE, episodes[0]) {
                if (isAlone) {
                    isAlone = false
                    runBlocking { b.localDownloads.download(TITLE, episodes[1]) {} }
                }
            }

            isAlone shouldBe false
            episodes.forEach { b.folders.folder(SHOW).resolve(it).readText() shouldBe "the same" }
        }
    }

    private companion object {
        val TITLE = LocalTitleKey(EntryType.ANIME, SHOW)
    }
}
