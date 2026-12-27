package app.katari.sync.client.localsource

import app.katari.localtitle.LocalTitleKey
import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.kind.localtitle.id
import app.katari.sync.client.part.DataGroup
import app.katari.sync.client.rows
import app.katari.sync.client.run.SyncOutcome
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class LocalTitleDeletionTest {

    @TempDir
    lateinit var directory: File

    @Test
    fun `a title deleted from the server takes its downloads along, but no file a person put or changed`(): Unit =
        runBlocking {
            withLocalDevices(directory) { _, _, a, b ->
                a.sendsShow(ONE, TWO, THREE)
                b.folders.put(SHOW, THREE, "third")
                b.sql(*localShow(ONE, TWO, THREE))
                b.syncLocalSource()
                b.sendLocalTitles()
                listOf(ONE, TWO).forEach { b.localDownloads.download(TITLE, it) {} }
                b.folders.put(SHOW, TWO, "edited on b")

                a.titleDeletion.delete(TITLE.id, ownFilesToo = false)
                a.sync() shouldBe SyncOutcome.SYNCED
                a.localDeletions.deleteAll() shouldBe true
                b.sync() shouldBe SyncOutcome.SYNCED
                b.localDeletions.deleteAll() shouldBe true

                a.showFiles() shouldContainExactly listOf(ONE, TWO, THREE)
                b.showFiles() shouldContainExactly listOf(TWO, THREE)

                // Neither device puts the title back by itself
                b.sendLocalTitles()
                a.sendLocalTitles()
                a.filesOnServer().shouldBeEmpty()
            }
        }

    @Test
    fun `deleted everywhere, it takes the files on every device along that the server had`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            a.sendsShow(ONE, TWO)
            b.folders.put(SHOW, ONE, "first")
            b.sql(*localShow(ONE, TWO))
            b.syncLocalSource()
            b.sendLocalTitles()
            b.holdings.tell(b.deviceId())
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED
            b.folders.put(SHOW, THREE, "not sent yet")
            val _ = b.titleCheck.check(TITLE.id, b.deviceId(), onRecorded = {})

            // The card with b's files is out as it hears of it
            val card = directory.resolve("card")
            b.folders.folder(SHOW).renameTo(card) shouldBe true
            a.titleDeletion.delete(TITLE.id, ownFilesToo = true)
            a.sync() shouldBe SyncOutcome.SYNCED
            a.localDeletions.deleteAll() shouldBe true
            b.sync() shouldBe SyncOutcome.SYNCED
            b.localDeletions.deleteAll() shouldBe false
            card.renameTo(b.folders.folder(SHOW)) shouldBe true
            b.localDeletions.deleteAll() shouldBe true

            a.showFiles().shouldBeEmpty()
            b.showFiles() shouldContainExactly listOf(THREE)
            b.sendLocalTitles()
            a.sync() shouldBe SyncOutcome.SYNCED
            a.filesOnServer().shouldBeEmpty()
        }
    }

    @Test
    fun `a device that left the local source out meanwhile loses nothing`(): Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            a.sendsShow(ONE, TWO)
            b.folders.put(SHOW, ONE, "first")
            b.sql(*localShow(ONE, TWO))
            b.syncLocalSource()
            b.sendLocalTitles()
            b.localDownloads.download(TITLE, TWO) {}

            b.choiceChanges.syncData(DataGroup.LOCAL_SOURCE, on = false)
            b.sync() shouldBe SyncOutcome.SYNCED
            a.titleDeletion.delete(TITLE.id, ownFilesToo = true)
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            b.syncLocalSource()
            b.sync() shouldBe SyncOutcome.SYNCED

            b.localDeletions.deleteAll() shouldBe true
            b.showFiles() shouldContainExactly listOf(ONE, TWO)
            b.filesOnServer().shouldBeEmpty()
        }
    }

    private suspend fun SyncingTestDevice.sendsShow(vararg episodes: String) {
        episodes.forEach { folders.put(SHOW, it, CONTENTS.getValue(it)) }
        sql(*localShow(*episodes))
        syncLocalSource()
        sendLocalTitles()
    }

    private fun SyncingTestDevice.showFiles(): List<String> =
        folders.folder(SHOW).list().orEmpty().toList().sorted()

    private suspend fun SyncingTestDevice.filesOnServer(): List<String> =
        local.rows("SELECT path FROM sync_local_source_files ORDER BY path")

    private companion object {
        val TITLE = LocalTitleKey(EntryType.ANIME, SHOW)
        const val ONE = "Episode 1.mkv"
        const val TWO = "Episode 2.mkv"
        const val THREE = "Episode 3.mkv"
        val CONTENTS = mapOf(ONE to "first", TWO to "second", THREE to "third")
    }
}
