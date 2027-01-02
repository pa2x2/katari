package app.katari.localtitle.inside.epub

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.ZoneOffset

class EpubDateTest {

    @Test
    fun `each form an epub dates itself in is read, and one without a real date has none`() {
        fun read(text: String) = epubDateMillis(text, ZoneOffset.ofHours(1))

        read("2024-03-03T08:20:00Z") shouldBe 1709454000000L
        read("2024-03-03T10:20:00+02:00") shouldBe 1709454000000L
        read("2024-03-03T10:20+02:00") shouldBe 1709454000000L
        read("2024-03-03") shouldBe 1709420400000L
        read("2024-03") shouldBe 1709247600000L
        read("2024") shouldBe 1704063600000L
        read("0101-01-01T00:00:00+00:00") shouldBe null
        read("March 2024") shouldBe null
    }
}
