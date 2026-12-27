package app.katari.sync.server.localtitle.importing

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.server.TestServer
import app.katari.sync.server.localtitle.StoredLocalTitle
import app.katari.sync.server.localtitle.editor.SaveOutcome
import app.katari.sync.server.localtitle.editor.TitleChanges
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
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
            show.resolve("details.json").writeText("""{"author": "Folder"}""")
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
            server.services.titleSaving.save(account, set) shouldBe SaveOutcome.Saved

            show.resolve("Episode 2.mkv").writeText("two")
            import() shouldBe null

            title.files.map { it.path } shouldContainExactlyInAnyOrder
                listOf("Episode 1.mkv", "Episode 2.mkv", "details.json")
            title.details?.author shouldBe "Page"
            title.details?.chapters?.map { it.file to it.name }?.first() shouldBe ("Episode 1.mkv" to "The first")
            title.details?.chapters?.map { it.file } shouldContainExactly listOf("Episode 1.mkv", "Episode 2.mkv")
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
        val title: StoredLocalTitle get() = server.services.localTitles.list(account).single()

        fun import(onCopied: () -> Unit = {}): ImportProblem? = with(server.services) {
            val folder = ImportFolder(show.parent).titles().single()
            val title = folderReading.read(account, folder, localTitles.list(account))
            TitleImporting(files, titleArranging, titleSaving).import(
                accountId = account,
                name = folder.name,
                title = title.shouldBeInstanceOf<FolderContent.Title>(),
                library = emptyList(),
            ) { onCopied() }
        }
    }
}
