package app.katari.presentation.kit.progress

import io.kotest.matchers.collections.shouldBeSortedWith
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class RingPiecesTest {
    @Test
    fun `failed parts filling most of a big group leave the done ones a lit piece`() {
        val ring = ringPieces(total = 20, done = 1f, failed = 19)

        ring.lit shouldBe 1f
        ring.failed shouldBe 7
    }

    @Test
    fun `a big group's ring never steps back while its parts download one after another`() {
        val lit = (0..200).map { ringPieces(total = 20, done = it / 10f, failed = 0).lit }

        lit.shouldBeSortedWith(naturalOrder())
        lit.last() shouldBe 8f
    }
}
