package app.katari.sync.server.localtitle.importing

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.TestServer
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.editor.NewFile
import app.katari.sync.server.localtitle.editor.SaveOutcome
import app.katari.sync.server.localtitle.editor.TitleChanges
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.coroutines.cancellation.CancellationException
import kotlin.io.path.createDirectories
import kotlin.io.path.createDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.writeText

class TitleImportingTest {

    @Test
    fun `importing a folder again adds its new files and keeps what was set on the page`(@TempDir directory: Path) =
        withFolder(directory) {
            show.resolve("details.json").writeText("""{"author": "Folder", "_from": "a friend"}""")
            show.resolve("Episode 1.mkv").writeText("one")
            import() shouldBe null
            val imported = title
            val chapters = listOf(LocalTitleDetails.Chapter(file = "Episode 1.mkv", name = "The first"))
            val set = TitleChanges(
                key = imported.key,
                type = imported.type,
                details = LocalTitleDetails(author = "Page", chapters = chapters),
                overOthers = true,
            )
            server.services.titleSaving.save(account, set).shouldBeInstanceOf<SaveOutcome.Saved>()

            show.resolve("Episode 2.mkv").writeText("two")
            import() shouldBe null

            title.files.map { it.path } shouldContainExactlyInAnyOrder
                listOf("Episode 1.mkv", "Episode 2.mkv", "details.json")
            title.details?.author shouldBe "Page"
            title.detailsFile?.text?.contains("a friend") shouldBe true
            title.details?.chapters shouldBe chapters
            title.chapterCount shouldBe 2
        }

    @Test
    fun `what changed about the title while its files were copied stays`(@TempDir directory: Path) =
        withFolder(directory) {
            show.resolve("Episode 1.mkv").writeText("one")
            import() shouldBe null
            listOf("Episode 2.mkv", "Episode 3.mkv").forEach { show.resolve(it).writeText("imported") }
            val opened = title
            val added = server.upload(account, "added meanwhile", FileCategory.LOCAL_TITLE)
            val meanwhile = TitleChanges(
                key = opened.key,
                type = opened.type,
                details = LocalTitleDetails(author = "Meanwhile"),
                newFiles = listOf(NewFile("Episode 2.mkv", sha256 = added.sha256, modifiedAt = 0)),
                detailsBefore = opened.detailsFile?.file?.sha256,
            )

            import { val _ = server.services.titleSaving.save(account, meanwhile) } shouldBe null

            title.details?.author shouldBe "Meanwhile"
            title.file("Episode 2.mkv")?.file?.sha256 shouldBe added.sha256
            title.chapterCount shouldBe 3
        }

    @Test
    fun `pictures in a hidden folder come along, as from a device, though they are no chapter`(
        @TempDir directory: Path,
    ) = withFolder(directory) {
        show.resolve("details.json").writeText("""{"cover": ".art/poster.png"}""")
        show.resolve("Episode 1.mkv").writeText("one")
        show.resolve(".art").createDirectory().resolve("poster.png").writeText("poster")

        import() shouldBe null

        title.coverPath shouldBe ".art/poster.png"
        title.chapterCount shouldBe 1
    }

    @Test
    fun `an import that is stopped leaves nothing on the server`(@TempDir directory: Path) =
        withFolder(directory) {
            listOf("Episode 1.mkv", "Episode 2.mkv").forEach { show.resolve(it).writeText("episode") }
            var copies = 0

            assertThrows<CancellationException> {
                import { if (++copies == 2) throw CancellationException("Stopped") }
            }

            server.services.localTitles.list(account).shouldBeEmpty()
            server.services.storage.accounts.summary(account)?.storedBytes shouldBe 0
            directory.resolve("data/uploads").listDirectoryEntries().shouldBeEmpty()
        }

    private fun withFolder(directory: Path, test: ImportingAccount.() -> Unit) {
        val show = directory.resolve("import/Show").createDirectories()
        TestServer(directory.resolve("data").createDirectory()).use { ImportingAccount(it, show).test() }
    }

    /** An account beside an import folder with one title, whose folder is [show]. */
    private class ImportingAccount(val server: TestServer, val show: Path) {
        val account = server.account()
        val title: StoredLocalTitle
            get() = server.services.localTitles.let { checkNotNull(it.find(account, it.list(account).single().key)) }

        fun import(onCopied: () -> Unit = {}): ImportProblem? = with(server.services) {
            val folder = ImportFolder(show.parent).titles().single()
            val title = folderReading.read(account, folder, localTitles.folders(account))
            TitleImporting(localTitles, files, titleArranging, titleSaving).import(
                accountId = account,
                name = folder.name,
                title = title.shouldBeInstanceOf<FolderContent.Title>(),
                library = emptyList(),
            ) { onCopied() }
        }
    }
}
