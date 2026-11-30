package app.katari.sync.server.activity

import app.katari.sync.server.TestServer
import app.katari.sync.server.record
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class AccountActivityTest {

    @Test
    fun `a push retried after its answer was lost is not counted again`(@TempDir dataDirectory: Path) {
        TestServer(dataDirectory).use { server ->
            val account = server.account()
            val phone = server.device(account)
            val created = record("entry:1", basedOn = 0, changeId = "created")
            val deleted = record("entry:2", basedOn = 0, deleted = true, changeId = "deleted")

            phone.push(created, deleted)
            phone.push(created, deleted, record("entry:3", basedOn = 0, changeId = "new"))

            val hour = server.services.activity.of(account).hours.single()
            hour.kinds shouldBe mapOf("entry" to KindCount(sent = 3, sentDeleted = 1))
        }
    }
}
