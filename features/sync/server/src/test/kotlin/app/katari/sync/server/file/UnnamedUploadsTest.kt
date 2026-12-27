package app.katari.sync.server.file

import app.katari.sync.protocol.file.FileCategory
import app.katari.sync.server.TestServer
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.io.path.readText

class UnnamedUploadsTest {

    @Test
    fun `a last part sent again because its answer was lost gives the same file, to its own account only`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val (anna, ben) = listOf(server.account("anna"), server.account("ben"))
            server.part(anna, offset = 0, "one ") shouldBe UnnamedUploadOutcome.Received(4)
            val stored = server.part(anna, offset = 4, "two").shouldBeInstanceOf<UnnamedUploadOutcome.Stored>()

            server.part(anna, offset = 4, "two") shouldBe stored
            // Another account that made up the same id has sent nothing yet
            server.part(ben, offset = 4, "two") shouldBe UnnamedUploadOutcome.Received(0)

            fun fileOf(account: Long) = server.services.files.download(account, FileCategory.LOCAL_TITLE, stored.sha256)
            fileOf(anna).shouldNotBeNull().readText() shouldBe "one two"
            fileOf(ben).shouldBeNull()
        }
    }

    private fun TestServer.part(account: Long, offset: Long, bytes: String): UnnamedUploadOutcome = runBlocking {
        services.unnamedUploads.uploadPart(
            account,
            FileCategory.LOCAL_TITLE,
            id = "a".repeat(32),
            offset,
            size = 7,
            ByteReadChannel(bytes),
        )
    }
}
