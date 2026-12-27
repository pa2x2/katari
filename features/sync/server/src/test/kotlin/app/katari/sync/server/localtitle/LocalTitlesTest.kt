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
import app.katari.sync.server.record.RecordEdits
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

    @Test
    fun `what a deletion that was cut short left goes later, but not what a device sent since`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val device = server.device(account)
            val at = HybridTimestamp(server.clock.millis, counter = 0, device = device.device.id)
            val key = LocalTitleRecords.titleKey(SHOW)
            device.push(
                record(LocalTitleRecords.TITLE, key, title(at)),
                record(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(SHOW, EPISODE), episode(at)),
            )
            val services = server.services
            RecordEdits(services.storage, services.changes, server.clock)
                .edit(account) { delete(LocalTitleRecords.TITLE, key) }
            val sentSince = "Episode 2.mkv"
            device.push(
                record(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(SHOW, sentSince), episode(at, sentSince)),
            )

            services.localTitles.finishDeletions()

            services.localTitles.find(account, key)?.files?.map { it.path } shouldBe listOf(sentSince)
        }
    }

    @Test
    fun `a file that a device didn't know of as it deleted the title stays`(@TempDir dataDirectory: Path) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val device = server.device(account)
            val at = HybridTimestamp(server.clock.millis, counter = 0, device = device.device.id)
            val key = LocalTitleRecords.titleKey(SHOW)
            device.push(
                record(LocalTitleRecords.TITLE, key, title(at)),
                record(LocalTitleRecords.FILE, LocalTitleRecords.fileKey(SHOW, EPISODE), episode(at)),
            )
            val marker = Tombstone(deletedAt = at, last = LocalTitleRecords.TITLE.encode(title(at), previous = null))
            device.push(
                record(LocalTitleRecords.TITLE, key, title(at), basedOn = 1).copy(
                    deleted = true,
                    payload = ProtoBuf.encodeToByteArray(Tombstone.serializer(), marker),
                ),
            )

            server.services.localTitles.finishDeletions()

            server.services.localTitles.find(account, key)?.files?.map { it.path } shouldBe listOf(EPISODE)
        }
    }

    private fun holding(device: DeviceId, held: HeldTitle, at: HybridTimestamp) = record(
        LocalTitleRecords.HOLDING,
        LocalTitleRecords.holdingKey(SHOW, device),
        LocalHoldingPayload(SHOW.type, SHOW.folder, device, Stamped(held, at)),
    )

    private fun title(at: HybridTimestamp) =
        LocalTitlePayload(SHOW.type, SHOW.folder, cover = Stamped(null, at), inside = Stamped(null, at))

    private fun episode(at: HybridTimestamp, path: String = EPISODE) = LocalFilePayload(
        SHOW.type,
        SHOW.folder,
        path,
        Stamped(LocalFileContent(SyncedFile("0".repeat(64), size = 5), modifiedAt = 0), at),
    )

    private companion object {
        val SHOW = LocalTitleId("ANIME", "Show")
        const val EPISODE = "Episode 1.mkv"
        val WITH_OWN_FILES = DeviceId(8)
        val WITH_DOWNLOADS = DeviceId(9)
    }
}
