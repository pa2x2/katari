package app.katari.presentation.kit.progress

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RingPiecesTest {
    @Test
    fun `failed parts filling most of a big group leave the done ones a lit piece`() {
        val ring = ringPieces(total = 20, done = 1, underway = 0f, failed = 19)

        ring.lit shouldBe 1f
        ring.failed shouldBe 7
    }
}
