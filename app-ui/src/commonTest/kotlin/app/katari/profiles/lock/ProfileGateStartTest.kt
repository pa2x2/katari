package app.katari.profiles.lock

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ProfileGateStartTest {
    @Test
    fun `a locked profile stays shut where its unlock can't be asked for`() {
        profileGateStart(picksProfile = false, locked = true, canAuthenticate = false) shouldBe ProfileGateStart.Pick
        profileGateStart(picksProfile = false, locked = true, canAuthenticate = true) shouldBe ProfileGateStart.Unlock
    }
}
