package app.katari.sync.client.localsource.download

import app.katari.localtitle.LocalTitleKey
import app.katari.sync.client.SyncingTestDevice
import app.katari.sync.client.kind.localtitle.id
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
                EPISODES.forEach { b.localDownloads.update(TITLE.id, it) }

                b.content(DOWNLOADED) shouldBe "second, longer cut"
                b.content(EDITED) shouldBe "edited on b"
                b.content(OWN) shouldBe "b's own"

                b.localRemoval.delete(TITLE, EPISODES.toList())
                b.folders.folder(SHOW).list().orEmpty().toList().sorted() shouldContainExactly listOf(EDITED, OWN)
            }
        }

    @Test
    fun `chapters and pages a person put on two devices stay as one changes them, while the details follow`(): Unit =
        runBlocking {
            withLocalDevices(directory) { _, _, a, b ->
                listOf(a, b).forEach {
                    it.folders.put(SHOW, PAGE, "the whole page")
                    it.sendsOwnShow("the whole episode", FIRST_DETAILS)
                }

                a.folders.put(SHOW, OWN, "cut off")
                a.folders.put(SHOW, PAGE, "cut off")
                a.folders.put(SHOW, DETAILS, NEW_DETAILS)
                a.sendLocalTitles()
                b.sync() shouldBe SyncOutcome.SYNCED
                listOf(OWN, PAGE, DETAILS).forEach { b.localDownloads.update(TITLE.id, it) }

                b.content(OWN) shouldBe "the whole episode"
                b.content(PAGE) shouldBe "the whole page"
                b.content(DETAILS) shouldBe NEW_DETAILS
            }
        }

    @Test
    fun `what stayed here of a deleted title isn't replaced by the files of a new one of its name`(): Unit =
        runBlocking {
            withLocalDevices(directory) { _, _, a, b ->
                listOf(a, b).forEach { it.sendsOwnShow("episode", FIRST_DETAILS) }
                a.titleDeletion.delete(TITLE.id, ownFilesToo = false)
                a.sync() shouldBe SyncOutcome.SYNCED
                b.sync() shouldBe SyncOutcome.SYNCED

                a.folders.put(SHOW, DETAILS, NEW_DETAILS)
                a.titleChoices.keepOnServer(TITLE.id)
                a.sendLocalTitles()
                b.sync() shouldBe SyncOutcome.SYNCED
                b.localDownloads.update(TITLE.id, DETAILS)

                b.content(DETAILS) shouldBe FIRST_DETAILS
            }
        }

    @Test
    fun `a title kept only here keeps its files, but not downloads, as another device changes and deletes it`():
        Unit = runBlocking {
        withLocalDevices(directory) { _, _, a, b ->
            listOf(a, b).forEach { it.sendsOwnShow("episode", FIRST_DETAILS) }
            b.titleChoices.keepHere(TITLE.id)
            b.sync() shouldBe SyncOutcome.SYNCED
            a.sync() shouldBe SyncOutcome.SYNCED

            a.folders.put(SHOW, DOWNLOADED, "first cut")
            a.titleChoices.keepOnServer(TITLE.id)
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.localDownloads.download(TITLE, DOWNLOADED) {}
            a.folders.put(SHOW, DETAILS, NEW_DETAILS)
            a.folders.put(SHOW, DOWNLOADED, "second, longer cut")
            a.sendLocalTitles()
            b.sync() shouldBe SyncOutcome.SYNCED
            b.changedElsewhere() shouldContainExactly listOf(DOWNLOADED)

            a.titleDeletion.delete(TITLE.id, ownFilesToo = true)
            a.sync() shouldBe SyncOutcome.SYNCED
            b.sync() shouldBe SyncOutcome.SYNCED
            b.localDeletions.deleteAll() shouldBe true
            b.folders.folder(SHOW).list().orEmpty().toList().sorted() shouldContainExactly listOf(OWN, DETAILS)
        }
    }

    @Test
    fun `a file downloaded while the card with the person's own was out doesn't make that one a download`(): Unit =
        runBlocking {
            withLocalDevices(directory) { _, _, _, b ->
                b.sendsOwnShow("episode", FIRST_DETAILS)
                val card = directory.resolve("card")
                b.folders.folder(SHOW).renameTo(card) shouldBe true
                b.localDownloads.download(TITLE, OWN) {}
                b.folders.folder(SHOW).deleteRecursively() shouldBe true
                card.renameTo(b.folders.folder(SHOW)) shouldBe true
                b.sendLocalTitles()

                b.localRemoval.delete(TITLE, listOf(OWN))

                b.content(OWN) shouldBe "episode"
            }
        }

    private suspend fun SyncingTestDevice.sendsOwnShow(episode: String, details: String) {
        folders.put(SHOW, OWN, episode)
        folders.put(SHOW, DETAILS, details)
        sql(*localShow(OWN))
        syncLocalSource()
        sendLocalTitles()
    }

    private suspend fun SyncingTestDevice.changedElsewhere(): List<String> =
        local.handler.awaitList { sync_local_sourceQueries.changedElsewhere() }.map { it.path }

    private fun SyncingTestDevice.content(path: String): String = folders.folder(SHOW).resolve(path).readText()

    private companion object {
        val TITLE = LocalTitleKey(EntryType.ANIME, SHOW)
        const val DOWNLOADED = "Episode 1.mkv"
        const val EDITED = "Episode 2.mkv"
        const val OWN = "Episode 3.mkv"
        val EPISODES = arrayOf(DOWNLOADED, EDITED, OWN)
        const val PAGE = "Extras/Page 1.png"
        const val DETAILS = "details.json"
        const val FIRST_DETAILS = """{"author": "First"}"""
        const val NEW_DETAILS = """{"author": "Someone new"}"""
    }
}
