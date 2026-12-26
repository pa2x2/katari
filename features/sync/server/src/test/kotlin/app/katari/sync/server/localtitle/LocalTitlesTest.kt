package app.katari.sync.server.localtitle

import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalTitleId
import app.katari.sync.records.localtitle.LocalTitlePayload
import app.katari.sync.records.localtitle.LocalTitleRecords
import app.katari.sync.records.payload.Stamped
import app.katari.sync.records.payload.SyncedFile
import app.katari.sync.records.payload.Tombstone
import app.katari.sync.server.TestServer
import app.katari.sync.server.record
import app.katari.sync.server.record.PullOutcome
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class LocalTitlesTest {

    @Test
    fun `a title deleted on the page stays deleted over a device whose clock runs ahead, in its own account only`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val accounts = listOf(server.account("anna"), server.account("ben"))
            val aheadByDay = HybridTimestamp(server.clock.millis + 86_400_000, counter = 3, device = DeviceId(7))
            val (annas, bens) = accounts.map { server.device(it) }
            listOf(annas, bens).forEach { device ->
                device.push(
                    record(LocalTitleRecords.titleKey(SHOW), basedOn = 0).copy(
                        kind = LocalTitleRecords.TITLE.name,
                        payload = LocalTitleRecords.TITLE.encode(title(aheadByDay), previous = null),
                    ),
                    record(LocalTitleRecords.fileKey(SHOW, EPISODE), basedOn = 0).copy(
                        kind = LocalTitleRecords.FILE.name,
                        payload = LocalTitleRecords.FILE.encode(episode(aheadByDay), previous = null),
                    ),
                )
            }

            server.services.localTitles.delete(accounts[0], LocalTitleRecords.titleKey(SHOW), ownFilesToo = true)

            val markers = annas.pull(after = 2).shouldBeInstanceOf<PullOutcome.Page>().page.records.map { it.record }
            markers shouldHaveSize 2
            val tombstones = markers.associate {
                it.kind to
                    ProtoBuf.decodeFromByteArray(Tombstone.serializer(), it.payload)
            }
            tombstones.values.forEach { it.deletedAt shouldBeGreaterThan aheadByDay }
            val last = LocalTitleRecords.TITLE.decode(tombstones.getValue(LocalTitleRecords.TITLE.name).last)
            last.deletesOwnFiles shouldBe true
            server.services.localTitles.list(accounts[0]) shouldHaveSize 0
            server.services.localTitles.list(accounts[1]).map { it.name to it.chapterCount } shouldBe
                listOf("Show" to 1)
        }
    }

    private fun title(at: HybridTimestamp) =
        LocalTitlePayload(SHOW.type, SHOW.folder, cover = Stamped(null, at), inside = Stamped(null, at))

    private fun episode(at: HybridTimestamp) = LocalFilePayload(
        SHOW.type,
        SHOW.folder,
        EPISODE,
        Stamped(LocalFileContent(SyncedFile("0".repeat(64), size = 5), modifiedAt = 0), at),
    )

    private companion object {
        val SHOW = LocalTitleId("ANIME", "Show")
        const val EPISODE = "Episode 1.mkv"
    }
}
