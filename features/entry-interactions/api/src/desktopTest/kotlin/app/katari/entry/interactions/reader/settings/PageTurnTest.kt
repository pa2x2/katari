package app.katari.entry.interactions.reader.settings

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

// On the desktop, as Android host tests have no string resources for PageTurn to load
class PageTurnTest {
    @Test
    fun `entry overrides sync both ways with a device that still has the animate switch`() {
        // That device reads and writes the override with the switch's Boolean codec, under the same key
        PageTurn.codec.encode(PageTurn.SLIDE) shouldBe "true"
        PageTurn.codec.encode(PageTurn.OFF) shouldBe "false"
        PageTurn.codec.decode("true") shouldBe PageTurn.SLIDE
        PageTurn.codec.decode("false") shouldBe PageTurn.OFF
    }
}
