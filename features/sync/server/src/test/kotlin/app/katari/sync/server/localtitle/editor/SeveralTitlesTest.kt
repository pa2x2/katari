package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.TestServer
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class SeveralTitlesTest {

    @Test
    fun `genres added to a title join those its files give and nothing else of it changes`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            fun file(path: String, content: String) =
                NewFile(path, sha256 = server.upload(account, content, FileCategory.LOCAL_TITLE).sha256, modifiedAt = 0)
            val saved = server.services.titleSaving.save(
                account,
                TitleChanges(
                    type = EntryType.MANGA,
                    details = LocalTitleDetails(title = "Comic", author = "Page"),
                    newFiles = listOf(
                        file("Chapter 1.cbz", "pages"),
                        file("ComicInfo.xml", "<ComicInfo><Genre>Fantasy</Genre></ComicInfo>"),
                    ),
                ),
            ).shouldBeInstanceOf<SaveOutcome.Saved>()

            val changed = LocalTitleDetails(genre = listOf("fantasy", "Horror"))
            server.services.severalTitles.change(account, SeveralChanges(listOf(saved.key), changed))

            server.services.localTitles.find(account, saved.key)?.details shouldBe
                LocalTitleDetails(author = "Page", genre = listOf("Fantasy", "Horror"), singleChapter = true)
        }
    }
}
