package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.TestServer
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.security.MessageDigest
import kotlin.io.path.readText

class PartialFilesTest {

    @Test
    fun `parts sent before and after a restart make one file, and a part that starts elsewhere changes nothing`(
        @TempDir dataDirectory: Path,
    ) {
        val content = "one two three"
        val sha256 = MessageDigest.getInstance("SHA-256").digest(content.encodeToByteArray()).toHexString()
        val account = TestServer(dataDirectory).use { server ->
            server.account().also {
                server.part(it, sha256, offset = 0, "one ", content.length) shouldBe UploadOutcome.Received(4)
            }
        }
        TestServer(dataDirectory).use { server ->
            // Another device sending the same file from its start hears where it has got to
            server.part(account, sha256, offset = 0, "one ", content.length) shouldBe UploadOutcome.Received(4)
            server.part(account, sha256, offset = 8, "three", content.length) shouldBe UploadOutcome.Received(4)
            server.part(account, sha256, offset = 4, "two ", content.length) shouldBe UploadOutcome.Received(8)
            server.part(account, sha256, offset = 8, "three", content.length) shouldBe
                UploadOutcome.Received(content.length.toLong())
            server.services.files.download(account, FileCategory.COVER, sha256).shouldNotBeNull().readText() shouldBe
                content
        }
    }

    private fun TestServer.part(account: Long, sha256: String, offset: Long, bytes: String, size: Int): UploadOutcome =
        runBlocking {
            services.files.uploadPart(
                account,
                FileCategory.COVER,
                sha256,
                offset,
                size.toLong(),
                ByteReadChannel(bytes),
            )
        }
}
