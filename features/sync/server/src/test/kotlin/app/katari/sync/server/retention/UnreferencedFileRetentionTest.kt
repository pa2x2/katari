package app.katari.sync.server.retention

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.protocol.file.FileClaimRequest
import app.katari.sync.server.TestServer
import app.katari.sync.server.record
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

class UnreferencedFileRetentionTest {

    @Test
    fun `a file a live record lists is kept however old, and goes a day after the record stops listing it`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val device = server.device(account)
            val cover = server.upload(account, "custom cover")
            device.push(record("entry:1", basedOn = 0).copy(files = listOf(cover)))
            val retention = UnreferencedFileRetention(server.services.storage, server.services.content, server.clock)

            server.clock.advance(30.days)
            retention.sweep()
            server.services.files.download(account, cover.category, cover.sha256).shouldNotBeNull()

            device.push(record("entry:1", basedOn = 1, deleted = true))
            retention.sweep()
            server.clock.advance(23.hours)
            retention.sweep()
            server.services.files.download(account, cover.category, cover.sha256).shouldNotBeNull()

            server.clock.advance(2.hours)
            retention.sweep()
            server.services.files.download(account, cover.category, cover.sha256).shouldBeNull()
        }
    }

    @Test
    fun `a file kept only after its record went gives way to a new one, and one still being pushed doesn't`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val device = server.device(account)
            val deleted = server.upload(account, "a".repeat(2_000))
            device.push(record("entry:1", basedOn = 0).copy(files = listOf(deleted)))
            server.clock.advance(2.days)
            device.push(record("entry:1", basedOn = 1, deleted = true))
            UnreferencedFileRetention(server.services.storage, server.services.content, server.clock).sweep()
            server.services.storage.accounts.setStorageLimit(account, 3_000)

            server.services.files.keep(account, FileCategory.COVER, ByteArray(3_000)).shouldBeNull()
            server.services.files.download(account, deleted.category, deleted.sha256).shouldNotBeNull()

            val new = server.upload(account, "b".repeat(2_000))
            server.services.files.download(account, deleted.category, deleted.sha256).shouldBeNull()

            server.services.files.keep(account, FileCategory.COVER, ByteArray(2_000)).shouldBeNull()
            server.services.files.download(account, new.category, new.sha256).shouldNotBeNull()
        }
    }

    @Test
    fun `a file no record lists yet survives a day from its upload or last claim`(@TempDir dataDirectory: Path) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val cover = server.upload(account, "cover still being pushed")
            val retention = UnreferencedFileRetention(server.services.storage, server.services.content, server.clock)

            retention.sweep()
            server.clock.advance(23.hours)
            retention.sweep()
            server.services.files.claim(account, FileClaimRequest(listOf(cover))).missing shouldBe emptyList()

            server.clock.advance(23.hours)
            retention.sweep()
            server.services.files.download(account, cover.category, cover.sha256).shouldNotBeNull()

            server.clock.advance(2.hours)
            retention.sweep()
            server.services.files.download(account, cover.category, cover.sha256).shouldBeNull()
            server.services.files.claim(account, FileClaimRequest(listOf(cover))).missing shouldContainExactly
                listOf(cover)
        }
    }
}
