package app.katari.sync.server.device

import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.protocol.device.LinkCodeAccount
import app.katari.sync.protocol.device.OneTimeCodeKind
import app.katari.sync.protocol.device.PasswordSignIn
import app.katari.sync.protocol.device.RegisterDeviceRequest
import app.katari.sync.server.TestServer
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import kotlin.time.Duration.Companion.minutes

class DeviceRegistrationTest {

    @Test
    fun `failed passwords block the account from every address until the back-off passes`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val passwords = server.services.passwords
            server.services.storage.accounts.create(
                "reader",
                passwords.hash("right password"),
                false,
                server.clock.millis,
            )
            fun signIn(password: String, from: String) = server.services.registration.register(
                RegisterDeviceRequest(DeviceDescription("Phone", "Android", "1"), PasswordSignIn("Reader", password)),
                remoteAddress = from,
            )

            repeat(6) { signIn("guess $it", from = "198.51.100.7") shouldBe RegistrationOutcome.Refused }

            signIn("right password", from = "198.51.100.7").shouldBeInstanceOf<RegistrationOutcome.Throttled>()
            signIn("right password", from = "203.0.113.9").shouldBeInstanceOf<RegistrationOutcome.Throttled>()
            server.clock.advance(1.minutes)
            signIn("right password", from = "203.0.113.9").shouldBeInstanceOf<RegistrationOutcome.Registered>()
        }
    }

    @Test
    fun `looking a link code up leaves it to join with and its wrong guesses count toward joining's limit`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val account = server.account("reader")
            val registration = server.services.registration
            fun join(code: String, from: String) = registration.register(
                RegisterDeviceRequest(DeviceDescription("Laptop", "Linux", "1"), linkCode = code),
                remoteAddress = from,
            )
            val code = server.services.devices.issueLinkCode(account, issuedBy = null).code

            repeat(2) {
                registration.lookUpCode(
                    code,
                    alsoInvites = false,
                    alsoResetCodes = false,
                    remoteAddress = "198.51.100.7",
                ) shouldBe
                    LinkCodeLookupOutcome.Found(LinkCodeAccount("reader", fromWebPage = true))
            }
            join(code, from = "198.51.100.7").shouldBeInstanceOf<RegistrationOutcome.Registered>()
            registration.lookUpCode(
                code,
                alsoInvites = false,
                alsoResetCodes = false,
                remoteAddress = "198.51.100.7",
            ) shouldBe
                LinkCodeLookupOutcome.Refused

            // With the used code, six failed guesses: the sixth blocks the address for joining as well
            val next = server.services.devices.issueLinkCode(account, issuedBy = null).code
            repeat(5) {
                registration.lookUpCode(
                    "WRONG-$it",
                    alsoInvites = false,
                    alsoResetCodes = false,
                    remoteAddress = "198.51.100.7",
                ) shouldBe
                    LinkCodeLookupOutcome.Refused
            }
            join(next, from = "198.51.100.7").shouldBeInstanceOf<RegistrationOutcome.Throttled>()
            registration.lookUpCode(next, alsoInvites = false, alsoResetCodes = false, remoteAddress = "198.51.100.7")
                .shouldBeInstanceOf<LinkCodeLookupOutcome.Throttled>()
            registration.lookUpCode(
                next,
                alsoInvites = false,
                alsoResetCodes = false,
                remoteAddress = "203.0.113.9",
            ) shouldBe
                LinkCodeLookupOutcome.Found(LinkCodeAccount("reader", fromWebPage = true))
        }
    }

    @Test
    fun `an invite is looked up only for an app that takes invites where it takes link codes`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val admin = server.account("admin", isAdmin = true)
            val code = checkNotNull(server.services.invites.issue(admin, note = null))
            val registration = server.services.registration

            // An app from before invites were looked up here reads every answer as a link code's account
            registration.lookUpCode(
                code,
                alsoInvites = false,
                alsoResetCodes = false,
                remoteAddress = "198.51.100.7",
            ) shouldBe
                LinkCodeLookupOutcome.Refused
            registration.lookUpCode(
                code,
                alsoInvites = true,
                alsoResetCodes = false,
                remoteAddress = "198.51.100.7",
            ) shouldBe
                LinkCodeLookupOutcome.Found(LinkCodeAccount(kind = OneTimeCodeKind.INVITE))
        }
    }
}
