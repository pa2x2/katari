package eu.kanade.presentation.more.stats.components

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class StatisticsPartOfDayTest {

    @Test
    fun `a peak across the edge of two parts of the day is named by its busiest hour`() {
        // Read off a real month: afternoon hours (12–16) add up to slightly more than evening ones, but 17–19 is the peak.
        val month = listOf(0L, 0, 0, 0, 9, 14, 24, 20, 40, 72, 76, 70, 73, 80, 47, 55, 84, 107, 116, 94, 14, 2, 2, 2)
        usualHour(month) shouldBe 18

        val lateNights = MutableList(24) { 0L }.apply {
            this[14] = 200
            this[23] = 90
            this[0] = 100
            this[1] = 80
        }
        usualHour(lateNights) shouldBe 0
    }
}
