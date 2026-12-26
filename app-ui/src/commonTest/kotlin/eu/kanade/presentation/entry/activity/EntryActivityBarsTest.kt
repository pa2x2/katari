package eu.kanade.presentation.entry.activity

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.statistics.entry.EntryActivityDay
import java.time.DayOfWeek
import java.time.LocalDate

class EntryActivityBarsTest {

    @Test
    fun `a title picked up again after years is charted by its recent days, not one bar after empty months`() {
        val chart = entryActivityBars(
            listOf(day("2023-05-10", 40L), day("2026-12-24", 61L), day("2026-12-25", 118L)),
            DayOfWeek.MONDAY,
        )!!

        chart.barsAreMonths shouldBe false
        chart.bars.map { it.durationMillis } shouldBe listOf(0L, 0L, 0L, 0L, 0L, 61L, 118L)
        chart.bars.first().startDate shouldBe LocalDate.parse("2026-12-19")
    }

    private fun day(localDate: String, duration: Long) = EntryActivityDay(localDate, duration)
}
