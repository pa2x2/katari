package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.localtitle.details.LocalTitleDetailsFile
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.RecordFormat
import app.katari.sync.records.localtitle.LibraryRequest
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitlePayload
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
            server.save(account, show(author = "Page", server.episode(account))).shouldBeInstanceOf<SaveOutcome.Saved>()
            val opened = server.title(account)
            device.pushDetails(opened, """{"author": "Device"}""")

            fun changes(overOthers: Boolean) = TitleChanges(
                key = opened.key,
                type = opened.type,
                details = LocalTitleDetails(author = "Page again"),
                detailsBefore = opened.detailsFile?.file?.sha256,
                overOthers = overOthers,
            )
            server.save(account, changes(overOthers = false)) shouldBe SaveOutcome.ChangedMeanwhile
            server.title(account).details?.author shouldBe "Device"

            server.save(account, changes(overOthers = true)).shouldBeInstanceOf<SaveOutcome.Saved>()
            server.title(account).details?.author shouldBe "Page again"
        }
    }

    @Test
    fun `the notes a person made in details json stay when the title is saved`(@TempDir dataDirectory: Path) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            server.save(account, show(author = "Page", server.episode(account))).shouldBeInstanceOf<SaveOutcome.Saved>()
            val opened = server.title(account)
            val written = """{"_from": "a friend", "chapters": [{"file": "Episode 1.mkv", "_seen": "in 2019"}]}"""
            server.device(account).pushDetails(opened, written)

            val chapters = listOf(LocalTitleDetails.Chapter(file = "Episode 1.mkv", name = "Pilot"))
            val details = LocalTitleDetails(author = "Page again", chapters = chapters)
            server.save(
                account,
                TitleChanges(opened.key, opened.type, details, overOthers = true),
            ).shouldBeInstanceOf<SaveOutcome.Saved>()

            val saved = server.title(account)
            saved.details shouldBe details
            saved.detailsFile?.text?.let { Regex("_from|a friend|_seen|in 2019").findAll(it).count() } shouldBe 4
        }
    }

    @Test
    fun `an episode a device adds is shown beside those the page listed without it`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            server.save(account, show(author = "Page", server.episode(account))).shouldBeInstanceOf<SaveOutcome.Saved>()
            val opened = server.title(account)
            val content = LocalFileContent(SyncedFile("e".repeat(64), size = 5), modifiedAt = 0)
            val added = "Episode 2.mkv"
            server.device(account).push(opened, LocalTitleRecords.FILE, LocalTitleRecords.fileKey(opened.id, added)) {
                LocalFilePayload(opened.id.type, opened.id.folder, added, Stamped(content, it))
            }

            val pilot = LocalTitleDetails.Chapter("Episode 1.mkv", name = "Pilot")
            val listed = LocalTitleDetails(chapters = listOf(pilot), leftOut = emptyList())
            val changes = TitleChanges(
                key = opened.key,
                type = opened.type,
                details = listed,
                detailsBefore = opened.detailsFile?.file?.sha256,
            )
            server.save(account, changes).shouldBeInstanceOf<SaveOutcome.Saved>()

            server.title(account).details?.chapters shouldBe listOf(pilot)
            server.title(account).chapterCount shouldBe 2
        }
    }

    @Test
    fun `a page neither replaces a chapter that was changed since it was opened nor lists one that is gone`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            fun file(path: String, content: String) =
                NewFile(path, sha256 = server.localFile(account, content), modifiedAt = 0)
            val first = file("Episode 1.mkv", "one")
            val files = listOf(first, file("Episode 2.mkv", "two"))
            val show = TitleChanges(type = EntryType.ANIME, details = LocalTitleDetails("Show"), newFiles = files)
            server.save(account, show).shouldBeInstanceOf<SaveOutcome.Saved>()
            val opened = server.title(account)
            fun changes(details: LocalTitleDetails, newFiles: List<NewFile>, removed: Set<String> = emptySet()) =
                TitleChanges(
                    key = opened.key,
                    type = opened.type,
                    details = details,
                    newFiles = newFiles,
                    removedFiles = removed,
                    detailsBefore = opened.detailsFile?.file?.sha256,
                    filesBefore = files.associate { it.path to it.sha256 },
                )

            val other =
                changes(LocalTitleDetails(), listOf(file(first.path, "from another page")), setOf("Episode 2.mkv"))
            server.save(account, other).shouldBeInstanceOf<SaveOutcome.Saved>()
            val replacing = changes(LocalTitleDetails(), listOf(file(first.path, "from this page")))
            server.save(account, replacing) shouldBe SaveOutcome.ChangedMeanwhile

            val listed = LocalTitleDetails(chapters = files.map { LocalTitleDetails.Chapter(it.path, name = it.path) })
            server.save(account, changes(listed, newFiles = emptyList())).shouldBeInstanceOf<SaveOutcome.Saved>()
            server.title(account).details?.chapters?.map { it.file } shouldBe listOf(first.path)
        }
    }

    @Test
    fun `an account can neither take a file of another into a title nor change its titles`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val (anna, ben) = listOf(server.account("anna"), server.account("ben"))
            val annas = show(author = "Anna", server.episode(anna))
            server.save(anna, annas).shouldBeInstanceOf<SaveOutcome.Saved>()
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

            server.save(
                account,
                TitleChanges(type = EntryType.MANGA, details = set, newFiles = files),
            ).shouldBeInstanceOf<SaveOutcome.Saved>()

            // A new title in one file opens straight away
            server.title(account).details shouldBe
                LocalTitleDetails(artist = "Artist", description = "", singleChapter = true)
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
            server.save(account, withdrawn).shouldBeInstanceOf<SaveOutcome.Saved>()
            server.title(account).requests shouldBe emptyMap()
        }
    }

    @Test
    fun `what a newer app found inside a title's files stays when the title is saved here`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val device = server.device(account)
            server.save(account, show(author = "Page", server.episode(account))).shouldBeInstanceOf<SaveOutcome.Saved>()
            val opened = server.title(account)
            val found = """{"artist":"Inside","status":"paused","rating":5}"""
            device.push(opened, LocalTitleRecords.TITLE, LocalTitleRecords.titleKey(opened.id)) { at ->
                LocalTitlePayload(opened.id.type, opened.id.folder, Stamped(null, at), Stamped(found, at))
            }
            server.title(account).inside?.artist shouldBe "Inside"

            val details = LocalTitleDetails(title = "Show", author = "Page again")
            val changes = TitleChanges(opened.key, opened.type, details, overOthers = true)
            server.save(account, changes).shouldBeInstanceOf<SaveOutcome.Saved>()

            server.title(account).insideText shouldBe found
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

    private fun TestServer.title(account: Long): StoredLocalTitle =
        services.localTitles.let { checkNotNull(it.find(account, it.list(account).single().key)) }

    private fun TestServer.LinkedTestDevice.pushDetails(title: StoredLocalTitle, text: String) {
        val key = LocalTitleRecords.fileKey(title.id, LocalTitleDetailsFile.NAME)
        val content = LocalFileContent(SyncedFile("d".repeat(64), text.length.toLong()), modifiedAt = 0, text = text)
        push(title, LocalTitleRecords.FILE, key) { at ->
            LocalFilePayload(title.id.type, title.id.folder, LocalTitleDetailsFile.NAME, Stamped(content, at))
        }
    }

    /** Pushes a record of [title] as this device changed it after the page saved it. */
    private fun <P : Any> TestServer.LinkedTestDevice.push(
        title: StoredLocalTitle,
        format: RecordFormat<P>,
        key: String,
        change: (HybridTimestamp) -> P,
    ) {
        val page = pull(after = 0).shouldBeInstanceOf<PullOutcome.Page>().page
        val at = HybridTimestamp(title.detailsFile!!.modifiedAt + 1, counter = 0, device = device.id)
        val basedOn = page.records.find { it.record.key == key }?.sequence ?: 0
        push(record(format, key, change(at), basedOn))
    }
}
