package tachiyomi.domain.library.random

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import tachiyomi.domain.library.model.LibrarySort.Reshuffle
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.ZoneId

class ReshuffledOrdersTest {

    private val zone = ZoneId.of("Europe/Vilnius")

    private fun at(text: String): Long = LocalDateTime.parse(text).atZone(zone).toInstant().toEpochMilli()

    private fun reshuffle(orders: LibraryRandomOrders, shown: ShownRandomOrder, shownAt: Long) = reshuffledOrders(
        orders = orders,
        shown = listOf(shown),
        shownAt = shownAt,
        runStartedAt = 0,
        zone = zone,
        firstDayOfWeek = DayOfWeek.MONDAY,
    )

    @Test
    fun `every day draws again once the local date changes, not a day after the draw, and only once`() {
        val orders = LibraryRandomOrders(mapOf(5L to LibraryRandomOrder(seed = 7, drawnAt = at("2026-11-30T23:30"))))
        val daily = ShownRandomOrder(scope = 5, reshuffle = Reshuffle.Daily, finishedReads = emptyList())

        reshuffle(orders, daily, at("2026-11-30T23:59")) shouldBe orders

        val nextMorning = at("2026-12-01T00:10")
        val redrawn = reshuffle(orders, daily, nextMorning)
        redrawn.of(5).drawnAt shouldBe nextMorning
        redrawn.of(5).seed shouldNotBe 7
        reshuffle(orders, daily, nextMorning) shouldBe redrawn
        reshuffle(redrawn, daily, nextMorning) shouldBe redrawn
    }

    @Test
    fun `finishing a title counts only between the draw and the moment the library is shown`() {
        val orders = LibraryRandomOrders(mapOf(5L to LibraryRandomOrder(seed = 7, drawnAt = at("2026-11-30T12:00"))))
        val shownAt = at("2026-11-30T18:00")
        fun shownWith(vararg reads: String) = ShownRandomOrder(5, Reshuffle.EntryRead, reads.map(::at))

        reshuffle(orders, shownWith("2026-11-30T11:00", "2026-11-30T18:30"), shownAt) shouldBe orders
        reshuffle(orders, shownWith("2026-11-30T11:00", "2026-11-30T17:00"), shownAt).of(5).drawnAt shouldBe shownAt
    }
}
