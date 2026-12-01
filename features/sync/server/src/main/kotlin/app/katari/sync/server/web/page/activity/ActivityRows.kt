package app.katari.sync.server.web.page.activity

import app.katari.sync.server.activity.AccountActivity
import app.katari.sync.server.activity.AccountEvent
import app.katari.sync.server.activity.Activity
import app.katari.sync.server.activity.ActivityDevice
import app.katari.sync.server.activity.DeviceHour
import app.katari.sync.server.activity.KindCount

/** One row of the Activity list, at [atMillis]: a device's hour of syncing, or an event. */
internal sealed interface ActivityRow {
    val atMillis: Long

    /** [kinds] are the hour's kinds the filter keeps, in the page's order: by area, then by name. */
    class Hour(val hour: DeviceHour, val kinds: List<Pair<ActivityKind, KindCount>>) : ActivityRow {
        override val atMillis = AccountActivity.startOf(hour.hour)
    }

    class Event(val event: AccountEvent) : ActivityRow {
        override val atMillis = event.atMillis
    }
}

/** A page of rows, newest first, and where the next page ends when there are older rows ([olderBefore]). */
internal class ActivityRowPage(val rows: List<ActivityRow>, val olderBefore: Long?)

/**
 * The rows [filter] keeps, a page of them. A data filter keeps only the hours with kinds of its area, and no events,
 * which have none. A page ends at an hour's end, so no device's hour is split over two pages.
 */
internal fun Activity.rows(filter: ActivityFilter): ActivityRowPage {
    val hourRows = hours
        .filter { filter.device == null || it.device.id == filter.device }
        .mapNotNull { hour ->
            val kinds = hour.kinds.map { (kind, count) -> activityKind(kind) to count }
                .filter { (kind) -> filter.area == null || kind.area == filter.area }
                .sortedWith(compareBy({ it.first.area.ordinal }, { it.first.name }))
            if (kinds.isEmpty()) null else ActivityRow.Hour(hour, kinds)
        }
    val eventRows = if (filter.area != null) {
        emptyList()
    } else {
        events.filter { filter.device == null || it.subject?.id == filter.device }.map(ActivityRow::Event)
    }
    val all = (hourRows + eventRows)
        .filter { filter.beforeMillis == null || it.atMillis < filter.beforeMillis }
        .sortedByDescending { it.atMillis }
    if (all.size <= PAGE_ROWS) return ActivityRowPage(all, olderBefore = null)
    val lastAt = all[PAGE_ROWS - 1].atMillis
    val page = all.takeWhile { it.atMillis >= lastAt }
    return ActivityRowPage(page, olderBefore = lastAt.takeIf { page.size < all.size })
}

/** Every device the activity names, for the device filter: by name, removed ones after the rest. */
internal fun Activity.devices(): List<ActivityDevice> =
    (hours.map { it.device } + events.flatMap { it.devices() })
        .distinctBy { it.id }
        .sortedWith(compareBy({ it.isRemoved }, { it.name.lowercase() }))

private fun AccountEvent.devices(): List<ActivityDevice> = when (this) {
    is AccountEvent.Linked -> listOf(device)
    is AccountEvent.Removed -> listOfNotNull(device, byDevice)
    is AccountEvent.SyncedDataDeleted -> emptyList()
}

// The device an event happened to.
private val AccountEvent.subject: ActivityDevice?
    get() = when (this) {
        is AccountEvent.Linked -> device
        is AccountEvent.Removed -> device
        is AccountEvent.SyncedDataDeleted -> null
    }

private const val PAGE_ROWS = 100
