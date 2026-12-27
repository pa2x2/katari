package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.localtitle.LibraryRequest
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import app.katari.sync.server.TestServer
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.record
import app.katari.sync.server.record.PullOutcome
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class TitleSavingTest {

    @Test
    fun `a page opened before a device changed the title saves over that only when told to`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val device = server.device(account)
            server.save(account, show(author = "Page", server.episode(account))) shouldBe SaveOutcome.Saved
            val opened = server.title(account)
            device.pushDetails(opened, """{"author": "Device"}""")

            fun changes(overOthers: Boolean) = TitleChanges(
                key = opened.key,
                type = opened.type,
                details = LocalTitleDetails(author = "Page again"),
                detailsBefore = opened.detailsFile?.file?.sha256,
                overOthers = overOthers,
            )
            server.save(account, changes(overOthers = false)) shouldBe SaveOutcome.ChangedByDevice
            server.title(account).details?.author shouldBe "Device"

            server.save(account, changes(overOthers = true)) shouldBe SaveOutcome.Saved
            server.title(account).details?.author shouldBe "Page again"
        }
    }

    @Test
    fun `an account can neither take a file of another into a title nor change its titles`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val (anna, ben) = listOf(server.account("anna"), server.account("ben"))
            val annas = show(author = "Anna", server.episode(anna))
            server.save(anna, annas) shouldBe SaveOutcome.Saved
            val title = server.title(anna)

            server.save(ben, annas).shouldBeInstanceOf<SaveOutcome.FilesGone>()
            val bens = TitleChanges(title.key, title.type, LocalTitleDetails(author = "Ben"), overOthers = true)
            server.save(ben, bens) shouldBe SaveOutcome.TitleGone

            server.services.localTitles.list(ben).shouldBeEmpty()
            server.title(anna).details?.author shouldBe "Anna"
        }
    }

    @Test
    fun `details json says only what the files don't, and what was cleared of what they say`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val comicInfo = "<ComicInfo><Writer>Writer</Writer><Summary>Story</Summary></ComicInfo>"
            val files = listOf(
                NewFile("Chapter 1.cbz", sha256 = server.localFile(account, "pages"), modifiedAt = 0),
                NewFile("ComicInfo.xml", sha256 = server.localFile(account, comicInfo), modifiedAt = 0),
            )
            val set = LocalTitleDetails(title = "Comic", author = "Writer", artist = "Artist", description = "")

            server.save(account, TitleChanges(type = EntryType.MANGA, details = set, newFiles = files)) shouldBe
                SaveOutcome.Saved

            server.title(account).details shouldBe LocalTitleDetails(artist = "Artist", description = "")
        }
    }

    @Test
    fun `a device is asked nothing more once the page has the title as that device does`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val device = server.device(account).device.id
            fun asks(inLibrary: Boolean) = listOf(LibraryChange(device.value.toString(), inLibrary, "work", "category"))

            server.save(account, show(author = "Page", server.episode(account), asks(inLibrary = true)))
            val title = server.title(account)
            title.requests shouldBe mapOf(device to LibraryRequest(inLibrary = true, "work", "category"))

            val details = checkNotNull(title.details)
            val before = title.detailsFile?.file?.sha256
            val withdrawn =
                TitleChanges(title.key, title.type, details, detailsBefore = before, library = asks(inLibrary = false))
            server.save(account, withdrawn) shouldBe SaveOutcome.Saved
            server.title(account).requests shouldBe emptyMap()
        }
    }

    private fun show(author: String, episode: NewFile, library: List<LibraryChange> = emptyList()) = TitleChanges(
        type = EntryType.ANIME,
        details = LocalTitleDetails(title = "Show", author = author),
        newFiles = listOf(episode),
        library = library,
    )

    private fun TestServer.episode(account: Long) =
        NewFile("Episode 1.mkv", sha256 = localFile(account, "an episode"), modifiedAt = 0)

    private fun TestServer.localFile(account: Long, content: String) =
        upload(account, content, FileCategory.LOCAL_TITLE).sha256

    private fun TestServer.save(account: Long, changes: TitleChanges) = services.titleSaving.save(account, changes)

    private fun TestServer.title(account: Long): StoredLocalTitle = services.localTitles.list(account).single()

    private fun TestServer.LinkedTestDevice.pushDetails(title: StoredLocalTitle, text: String) {
        val key = LocalTitleRecords.fileKey(title.id, LocalTitleDetailsFile.NAME)
        val page = pull(after = 0).shouldBeInstanceOf<PullOutcome.Page>().page
        val content = LocalFileContent(SyncedFile("d".repeat(64), text.length.toLong()), modifiedAt = 0, text = text)
        val at = HybridTimestamp(title.detailsFile!!.modifiedAt + 1, counter = 0, device = device.id)
        push(
            record(key, basedOn = page.records.first { it.record.key == key }.sequence).copy(
                kind = LocalTitleRecords.FILE.name,
                payload = LocalTitleRecords.FILE.encode(
                    LocalFilePayload(title.id.type, title.id.folder, LocalTitleDetailsFile.NAME, Stamped(content, at)),
                    previous = null,
                ),
            ),
        )
    }
}
