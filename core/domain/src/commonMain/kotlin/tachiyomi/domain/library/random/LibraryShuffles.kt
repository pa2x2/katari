package tachiyomi.domain.library.random

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.domain.library.model.LibrarySort.Reshuffle
import tachiyomi.domain.library.service.LibraryPreferences
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.random.Random
import kotlin.time.Clock

/**
 * Draws the orders random sorts show, and draws them again when a sort's [Reshuffle] says so. That is judged as of the
 * moment the library is shown: what happens while it is on screen waits for the next showing, so an order doesn't
 * change while someone looks at it. A title finished before then still counts when the library learns of it later.
 */
@Inject
@SingleIn(AppScope::class)
class LibraryShuffles {

    /** When this run of the app first needed an order: every order drawn in an earlier run is older. */
    private val runStartedAt = Clock.System.now().toEpochMilliseconds()

    fun draw(preferences: LibraryPreferences, scope: Long) {
        val order = LibraryRandomOrder(Random.nextInt(), Clock.System.now().toEpochMilliseconds())
        preferences.randomOrders.getAndSet { orders -> orders.copy(byScope = orders.byScope + (scope to order)) }
    }

    /** Keeps [scope]'s order but counts when it is drawn again from now, as for a reshuffle just chosen. */
    fun startOver(preferences: LibraryPreferences, scope: Long) {
        val now = Clock.System.now().toEpochMilliseconds()
        preferences.randomOrders.getAndSet { orders ->
            orders.copy(byScope = orders.byScope + (scope to orders.of(scope).copy(drawnAt = now)))
        }
    }

    /** [orders] with each of [shown] drawn again if it was due when the library was shown at [shownAt]. */
    fun reshuffled(orders: LibraryRandomOrders, shown: List<ShownRandomOrder>, shownAt: Long): LibraryRandomOrders =
        reshuffledOrders(
            orders = orders,
            shown = shown,
            shownAt = shownAt,
            runStartedAt = runStartedAt,
            zone = ZoneId.systemDefault(),
            firstDayOfWeek = WeekFields.of(Locale.getDefault()).firstDayOfWeek,
        )
}

/**
 * A random order the library shows: when it is drawn again, and when the entries it covers that are fully read were
 * last read (epoch milliseconds).
 */
data class ShownRandomOrder(val scope: Long, val reshuffle: Reshuffle, val finishedReads: List<Long>)

/**
 * The new seed comes from the old one and [shownAt] rather than a fresh random number, so working this out again for
 * the same showing, before the result is stored, gives the same order.
 */
internal fun reshuffledOrders(
    orders: LibraryRandomOrders,
    shown: List<ShownRandomOrder>,
    shownAt: Long,
    runStartedAt: Long,
    zone: ZoneId,
    firstDayOfWeek: DayOfWeek,
): LibraryRandomOrders {
    fun day(at: Long): LocalDate = Instant.ofEpochMilli(at).atZone(zone).toLocalDate()
    fun week(at: Long): LocalDate = day(at).with(TemporalAdjusters.previousOrSame(firstDayOfWeek))

    val redrawn = shown.mapNotNull { showing ->
        val order = orders.of(showing.scope)
        val due = when (showing.reshuffle) {
            Reshuffle.WhenChosen -> false
            Reshuffle.EachLaunch -> order.drawnAt < runStartedAt
            Reshuffle.Daily -> day(order.drawnAt) < day(shownAt)
            Reshuffle.Weekly -> week(order.drawnAt) < week(shownAt)
            Reshuffle.EntryRead -> showing.finishedReads.any { readAt -> readAt > order.drawnAt && readAt <= shownAt }
        }
        if (!due || order.drawnAt >= shownAt) return@mapNotNull null
        showing.scope to LibraryRandomOrder(Random(order.seed.toLong() xor shownAt).nextInt(), shownAt)
    }
    return if (redrawn.isEmpty()) orders else orders.copy(byScope = orders.byScope + redrawn)
}
