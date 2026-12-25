package app.katari.sourcemigration.extension

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class ExtensionMoveOrderTest {
    /** Moved first, a series arriving at another's place would leave with it when that one moves on. */
    @Test
    fun `a series arrives after the one in its place has left, and moves in a circle are set apart`() {
        val moves = listOf(1L to 2L, 2L to 3L, 4L to 3L, 7L to 8L, 8L to 7L)

        val order = moves.inMoveOrder(sourceId = { it.first }, targetId = { it.second })

        order.ordered shouldBe listOf(2L to 3L, 4L to 3L, 1L to 2L)
        order.circular shouldBe listOf(7L to 8L, 8L to 7L)
    }
}
