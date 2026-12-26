package app.katari.sync.client.localsource.download

import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.kind.localtitle.LocalTitleId
import app.katari.sync.client.localsource.SHOW
import app.katari.sync.client.localsource.localShow
import app.katari.sync.client.localsource.syncLocalSource
import app.katari.sync.client.localsource.withLocalDevices
import app.katari.sync.client.run.SyncOutcome
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import tachiyomi.source.local.server.LocalTitleKey
import java.io.File

class OwnFilesKeptTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `neither another device's change nor deleting downloads touches what the person put or changed here`(): Unit =
        runBlocking {
            withLocalDevices(directory) { _, _, a, b ->
                EPISODES.forEach { a.folders.put(SHOW, it, "first cut") }
                a.sql(*localShow(*EPISODES))
                a.syncLocalSource()
                b.syncLocalSource()
                a.sendLocalTitles()
                b.sync() shouldBe SyncOutcome.SYNCED

                b.folders.put(SHOW, OWN, "b's own")
                EPISODES.forEach { b.localDownloads.download(TITLE, it) {} }
                b.folders.put(SHOW, EDITED, "edited on b")
                EPISODES.forEach { a.folders.put(SHOW, it, "second, longer cut") }
                a.sendLocalTitles()
                b.sync() shouldBe SyncOutcome.SYNCED
                EPISODES.forEach { b.localDownloads.update(LocalTitleId(TITLE), it) }

                b.content(DOWNLOADED) shouldBe "second, longer cut"
                b.content(EDITED) shouldBe "edited on b"
                b.content(OWN) shouldBe "b's own"

                b.localRemoval.delete(TITLE, EPISODES.toList())
                b.folders.folder(SHOW).list().orEmpty().toList().sorted() shouldContainExactly listOf(EDITED, OWN)
            }
        }

    private fun SyncingTestDevice.content(path: String): String = folders.folder(SHOW).resolve(path).readText()

    private companion object {
        val TITLE = LocalTitleKey(EntryType.ANIME, SHOW)
        const val DOWNLOADED = "Episode 1.mkv"
        const val EDITED = "Episode 2.mkv"
        const val OWN = "Episode 3.mkv"
        val EPISODES = arrayOf(DOWNLOADED, EDITED, OWN)
    }
}
