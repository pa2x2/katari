package app.katari.core.common.chapter

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ChapterNumberTextTest {

    @Test
    fun `a letter counts as tenths only where the number has no decimals`() {
        ChapterNumberText.toDecimal("12") shouldBe 12.0
        ChapterNumberText.toDecimal("10.5") shouldBe 10.5
        ChapterNumberText.toDecimal("19a") shouldBe 19.1
        ChapterNumberText.toDecimal("19i") shouldBe 19.9
        ChapterNumberText.toDecimal("1.5a") shouldBe 1.5
        ChapterNumberText.toDecimal("-2") shouldBe -2.0
        ChapterNumberText.toDecimal("nan") shouldBe null
        ChapterNumberText.toDecimal("Extra 3") shouldBe null
    }

    @Test
    fun `a number that went through a float or a file name reads as it was meant`() {
        ChapterNumberText.of(12.1f.toDouble()) shouldBe "12.1"
        ChapterNumberText.normalize("012.0") shouldBe "12"
        ChapterNumberText.normalize("12.10") shouldBe "12.10"
        ChapterNumberText.normalize("0") shouldBe "0"
        ChapterNumberText.normalize("0.05a") shouldBe "0.05a"
    }
}
