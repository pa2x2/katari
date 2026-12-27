package app.katari.sync.server.localtitle.editor

import app.katari.localtitle.chapter.ChapterInside
import app.katari.localtitle.details.LocalTitleDetails
import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import app.katari.sync.server.TestServer
import app.katari.sync.server.record
import eu.kanade.tachiyomi.source.entry.EntryType
import io.kotest.matchers.shouldBe
import kotlinx.datetime.LocalDate
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.time.Instant

class TitleArrangingTest {

    @Test
    fun `chapters added to a list the person made take places by their names and move none of the others`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val arranged = server.services.titleArranging.arrange(
                server.account(),
                TitleDraft(
                    files = (0..5).map { DraftFile("Episode $it.mkv") },
                    details = LocalTitleDetails(chapters = chapters("Episode 3.mkv", "Not here.mkv", "Episode 1.mkv")),
                    added = setOf("Episode 4.mkv", "Episode 2.mkv", "Episode 0.mkv"),
                ),
            )

            arranged.listed?.map { it.file } shouldBe listOf(
                "Episode 0.mkv",
                "Episode 3.mkv",
                "Not here.mkv",
                "Episode 1.mkv",
                "Episode 2.mkv",
                "Episode 4.mkv",
            )
            arranged.unplaced.map { it.path to it.kind } shouldBe
                listOf("Episode 5.mkv" to UnplacedFile.Kind.CHAPTER)
        }
    }

    @Test
    fun `a chapter keeps its day whatever time zone the device that read it was in`(@TempDir dataDirectory: Path) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val startsOfDay = listOf("2024-04-30T10:15:00Z", "2024-05-01T00:00:00Z", "2024-05-01T10:00:00Z")
            val show = LocalTitleId(EntryType.MANGA, "Comic")
            val at = HybridTimestamp(server.clock.millis, counter = 0, device = DeviceId(7))
            server.device(account).push(
                *startsOfDay.mapIndexed { index, start ->
                    val inside = ChapterInside(date = Instant.parse(start).toEpochMilliseconds()).toJson()
                    val path = "Chapter $index.cbz"
                    val content = LocalFileContent(SyncedFile(sha256(index), size = 5), modifiedAt = 0, inside = inside)
                    record(LocalTitleRecords.fileKey(show, path), basedOn = 0).copy(
                        kind = LocalTitleRecords.FILE.name,
                        payload = LocalTitleRecords.FILE.encode(
                            LocalFilePayload(show.type, show.folder, path, Stamped(content, at)),
                            previous = null,
                        ),
                    )
                }.toTypedArray(),
            )

            val arranged = server.services.titleArranging.arrange(
                account,
                TitleDraft(
                    key = LocalTitleRecords.titleKey(show),
                    files = startsOfDay.indices.map { DraftFile("Chapter $it.cbz", sha256 = sha256(it)) },
                ),
            )

            arranged.named.map { it.date } shouldBe List(3) { LocalDate(2024, 5, 1) }
        }
    }

    private fun chapters(vararg files: String) = files.map { LocalTitleDetails.Chapter(it) }

    private fun sha256(index: Int) = "$index".repeat(64)
}
