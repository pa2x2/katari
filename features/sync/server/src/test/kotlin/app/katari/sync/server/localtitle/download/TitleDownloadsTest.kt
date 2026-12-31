package app.katari.sync.server.localtitle.download

import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import app.katari.sync.server.TestServer
import app.katari.sync.server.record
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class TitleDownloadsTest {

    @Test
    fun `a title's files go to its own account only, without those a device is still sending`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val (annas, bens) = listOf("anna", "ben").map(server::account)
            val device = server.device(annas)
            val at = HybridTimestamp(server.clock.millis, counter = 0, device = device.device.id)
            val video = server.upload(annas, "a video", FileCategory.LOCAL_TITLE)
            val content = LocalFileContent(SyncedFile(video.sha256, video.size), modifiedAt = 0)
            fun push(path: String, content: LocalFileContent) = device.push(
                record(
                    LocalTitleRecords.FILE,
                    LocalTitleRecords.fileKey(SHOW, path),
                    LocalFilePayload(SHOW.type, SHOW.folder, path, Stamped(content, at)),
                ),
            )
            push("Episode 1.mkv", content)
            // The account may have the same bytes from another title already
            push("Episode 2.mkv", content.copy(sender = device.device.id))
            val downloads = server.services.titleDownloads
            val key = LocalTitleRecords.titleKey(SHOW)

            val zip = checkNotNull(downloads.prepareZip(annas, key))

            zip.leftOut shouldBe 1
            downloads.file(annas, key, "Episode 2.mkv") shouldBe null
            downloads.file(annas, key, "Episode 1.mkv") shouldNotBe null
            downloads.zip(annas, checkNotNull(zip.id)) shouldNotBe null
            downloads.zip(bens, zip.id) shouldBe null
            downloads.file(bens, key, "Episode 1.mkv") shouldBe null
            downloads.prepareZip(bens, key) shouldBe null
        }
    }

    private companion object {
        val SHOW = LocalTitleId("ANIME", "Show")
    }
}
