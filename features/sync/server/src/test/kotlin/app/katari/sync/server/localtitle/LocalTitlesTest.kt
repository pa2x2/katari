package app.katari.sync.server.localtitle

import app.katari.sync.protocol.clock.HybridTimestamp
import app.katari.sync.protocol.device.DeviceId
import app.katari.sync.records.localtitle.HeldFiles
import app.katari.sync.records.localtitle.HeldTitle
import app.katari.sync.records.localtitle.LocalFileContent
import app.katari.sync.records.localtitle.LocalFilePayload
import app.katari.sync.records.localtitle.LocalHoldingPayload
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
                    record(LocalTitleRecords.TITLE, LocalTitleRecords.titleKey(SHOW), title(aheadByDay)),
                    record(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(SHOW, EPISODE), episode(aheadByDay)),
                    holding(WITH_OWN_FILES, HeldTitle(own = HeldFiles(count = 1, bytes = 5)), aheadByDay),
                    holding(WITH_DOWNLOADS, HeldTitle(downloaded = HeldFiles(count = 1, bytes = 5)), aheadByDay),
                )
            }

            server.services.localTitles.delete(accounts[0], LocalTitleRecords.titleKey(SHOW), ownFilesToo = true)

            val markers = annas.pull(after = 4).shouldBeInstanceOf<PullOutcome.Page>().page.records.map { it.record }
            markers shouldHaveSize 4
            val tombstones = markers.associate {
                it.kind to
                    ProtoBuf.decodeFromByteArray(Tombstone.serializer(), it.payload)
            }
            tombstones.values.forEach { it.deletedAt shouldBeGreaterThan aheadByDay }
            val last = LocalTitleRecords.TITLE.decode(tombstones.getValue(LocalTitleRecords.TITLE.name).last)
            last.deletesOwnFilesOn shouldBe listOf(WITH_OWN_FILES)
            server.services.localTitles.list(accounts[0]) shouldHaveSize 0
            server.services.localTitles.list(accounts[1]).map { it.name to it.chapterCount } shouldBe
                listOf("Show" to 1)
        }
    }

    private fun holding(device: DeviceId, held: HeldTitle, at: HybridTimestamp) = record(
        LocalTitleRecords.HOLDING,
        LocalTitleRecords.holdingKey(SHOW, device),
        LocalHoldingPayload(SHOW.type, SHOW.folder, device, Stamped(held, at)),
    )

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
        val WITH_OWN_FILES = DeviceId(8)
        val WITH_DOWNLOADS = DeviceId(9)
    }
}
