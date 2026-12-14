package app.katari.text.recognition.provider.openmodels.paddle

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RightToLeftLineOrderTest {

    @Test
    fun `numbers and Latin words keep their order while the Arabic around them reads from right to left`() {
        rightToLeftReadingOrder("12:30 ةعاسلا يف hello world لاق") shouldBe "قال hello world في الساعة 12:30"
    }
}
