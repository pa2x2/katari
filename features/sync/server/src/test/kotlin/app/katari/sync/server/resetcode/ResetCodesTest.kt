package app.katari.sync.server.resetcode

import app.katari.sync.protocol.device.DeviceDescription
import app.katari.sync.server.TestServer
import app.katari.sync.server.account.PasswordCheckOutcome
import app.katari.sync.server.administration.AdminOutcome
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

class ResetCodesTest {

    @Test
    fun `a reset code sets only its account's password, once, and waits while the account is disabled`(
        @TempDir dataDirectory: Path,
    ) {
        TestServer(dataDirectory).use { server ->
            val admin = server.account("admin", isAdmin = true)
            val anna = server.account("anna", password = "anna's old password")
            server.account("sam", password = "sam's own password")
            val services = server.services
            fun makeCode() = services.administration.makeResetCode(admin, anna)
                .shouldBeInstanceOf<AdminOutcome.Done<String>>().value
            fun signIn(username: String, password: String) =
                services.passwordCheck.check(username, password, remoteAddress = "192.0.2.1")
            val device = DeviceDescription("Phone", "Android", "1")

            val replaced = makeCode()
            val code = makeCode()
            signIn("anna", "anna's old password").shouldBeInstanceOf<PasswordCheckOutcome.Matched>()
            services.resetCodes.redeem(replaced, "a new password", device, "192.0.2.1") shouldBe ResetOutcome.Refused

            services.storage.accounts.setDisabled(anna, disabled = true)
            services.resetCodes.redeem(code, "a new password", device, "192.0.2.1") shouldBe ResetOutcome.Disabled
            services.storage.accounts.setDisabled(anna, disabled = false)

            val reset = services.resetCodes.redeem(code, "a new password", device, "192.0.2.1")
                .shouldBeInstanceOf<ResetOutcome.Reset>()
            reset.account.id shouldBe anna
            services.storage.devices.activeIn(anna).single().id shouldBe checkNotNull(reset.registered).device
            signIn("anna", "a new password").shouldBeInstanceOf<PasswordCheckOutcome.Matched>()
            signIn("anna", "anna's old password") shouldBe PasswordCheckOutcome.Wrong
            signIn("sam", "sam's own password").shouldBeInstanceOf<PasswordCheckOutcome.Matched>()
            services.resetCodes.redeem(code, "another password", null, "192.0.2.1") shouldBe ResetOutcome.Refused
        }
    }
}
