package app.katari.sync.server.web.page.activity

import app.katari.sync.server.activity.AccountActivity
import app.katari.sync.server.activity.AccountEvent
import app.katari.sync.server.activity.Activity
import app.katari.sync.server.activity.ActivityDevice
import app.katari.sync.server.activity.KindCount
import app.katari.sync.server.web.page.ButtonStyle
import app.katari.sync.server.web.page.PageSection
import app.katari.sync.server.web.page.linkButton
import app.katari.sync.server.web.page.respondPage
import io.ktor.server.application.ApplicationCall
import kotlinx.html.FlowContent
import kotlinx.html.FormMethod
import kotlinx.html.TBODY
import kotlinx.html.TR
import kotlinx.html.ThScope
import kotlinx.html.a
import kotlinx.html.button
import kotlinx.html.code
import kotlinx.html.details
import kotlinx.html.div
import kotlinx.html.form
import kotlinx.html.h1
import kotlinx.html.id
import kotlinx.html.label
import kotlinx.html.option
import kotlinx.html.p
import kotlinx.html.select
import kotlinx.html.small
import kotlinx.html.span
import kotlinx.html.summary
import kotlinx.html.table
import kotlinx.html.tbody
import kotlinx.html.td
import kotlinx.html.th
import kotlinx.html.thead
import kotlinx.html.time
import kotlinx.html.tr
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Whose Activity page it is: its address, and the page it goes back to. */
internal class ActivityPlace(
    val path: String,
    val backPath: String,
    val backLabel: String,
    val section: PageSection,
)

/**
 * An account's Activity page: each hour a device synced, with what it sent by area and what it received, and the
 * kinds under Details; and what happened to its devices and data on the way. Grouped by day, newest first, in the
 * server's time zone; the script moves the times and days into the viewer's.
 */
internal suspend fun ApplicationCall.respondActivity(
    activity: Activity,
    filter: ActivityFilter,
    place: ActivityPlace,
    nowMillis: Long,
) {
    val page = activity.rows(filter)
    respondPage("Activity", section = place.section) {
        a(href = place.backPath, classes = "back") { +"← ${place.backLabel}" }
        div("title") { h1 { +"Activity" } }
        p("lede") {
            +"When each device synced and what it sent and received, by the hour, for the last "
            +"${AccountActivity.KEPT_FOR.inWholeDays} days. Times are in your time zone."
        }
        div("card") {
            filters(activity.devices(), filter, place.path)
            if (page.rows.isEmpty()) {
                p("sub empty") {
                    +if (filter ==
                        ActivityFilter(null, null, null)
                    ) {
                        "Nothing yet."
                    } else {
                        "Nothing matches these filters."
                    }
                }
            } else {
                activityTable(page.rows, nowMillis)
            }
            page.olderBefore?.let { before ->
                div("more") {
                    linkButton("Show older", filter.copy(beforeMillis = before).path(place.path), ButtonStyle.Outlined)
                }
            }
        }
    }
}

/** A plain form, so filtering works without the script. */
private fun FlowContent.filters(devices: List<ActivityDevice>, filter: ActivityFilter, path: String) {
    form(action = path, method = FormMethod.get, classes = "filters") {
        label("visually-hidden") {
            attributes["for"] = "activity-device"
            +"Device"
        }
        select("in") {
            id = "activity-device"
            name = ActivityFilter.DEVICE
            option {
                value = ""
                +"All devices"
            }
            for (device in devices) {
                option {
                    value = device.id.value.toString()
                    selected = device.id == filter.device
                    +if (device.isRemoved) "${device.name} (removed)" else device.name
                }
            }
        }
        label("visually-hidden") {
            attributes["for"] = "activity-data"
            +"Data"
        }
        select("in") {
            id = "activity-data"
            name = ActivityFilter.DATA
            option {
                value = ""
                +"All data"
            }
            for (area in ActivityArea.entries) {
                option {
                    value = area.slug
                    selected = area == filter.area
                    +area.label.replaceFirstChar { it.uppercase() }
                }
            }
        }
        button(classes = ButtonStyle.Text.classes) { +"Show" }
    }
}

private fun FlowContent.activityTable(rows: List<ActivityRow>, nowMillis: Long) {
    val zone = ZoneId.systemDefault()
    val today = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
    table("list activity") {
        thead {
            tr {
                th(ThScope.col) { +"Time" }
                th(ThScope.col) { +"Device" }
                th(ThScope.col) { +"Sent" }
                th(ThScope.col, classes = "num") { +"Received" }
            }
        }
        tbody {
            var day: LocalDate? = null
            for (row in rows) {
                val at = Instant.ofEpochMilli(row.atMillis).atZone(zone)
                if (at.toLocalDate() != day) {
                    day = at.toLocalDate()
                    dayRow(dayLabel(at.toLocalDate(), today))
                }
                when (row) {
                    is ActivityRow.Hour -> hourRow(row, at.format(CLOCK))
                    is ActivityRow.Event -> eventRow(row.event, at.format(CLOCK))
                }
            }
        }
    }
}

// The script writes these again for the viewer's days, so its labels are the same.
private fun TBODY.dayRow(label: String) {
    tr("day") {
        th(ThScope.colGroup) {
            colSpan = "4"
            +label
        }
    }
}

private fun dayLabel(day: LocalDate, today: LocalDate): String = when (day) {
    today -> "Today"
    today.minusDays(1) -> "Yesterday"
    else -> day.format(DAY)
}

private fun TBODY.hourRow(row: ActivityRow.Hour, clock: String) {
    tr {
        timeCell(row.atMillis, clock)
        deviceCell(row.hour.device)
        td("what") {
            attributes["data-label"] = "Sent"
            val sent = row.kinds.filter { (_, count) -> count.sent > 0 }
            if (sent.isEmpty()) +"—" else +areaLine(sent)
            details("kinds") {
                summary { +"Details" }
                kindsTable(row.kinds)
            }
        }
        td("num") {
            attributes["data-label"] = "Received"
            val received = row.kinds.sumOf { (_, count) -> count.received }
            +if (received == 0L) "—" else received.toString()
        }
    }
}

/** What was sent, summed by area: "reading 36 · categories 363 (23 deleted)". */
private fun areaLine(kinds: List<Pair<ActivityKind, KindCount>>): String =
    kinds.groupBy { (kind) -> kind.area }.entries.joinToString(" · ") { (area, counts) ->
        val sent = counts.sumOf { (_, count) -> count.sent }
        val deleted = counts.sumOf { (_, count) -> count.sentDeleted }
        "${area.label} $sent" + if (deleted > 0) " ($deleted deleted)" else ""
    }

private fun FlowContent.kindsTable(kinds: List<Pair<ActivityKind, KindCount>>) {
    table("kinds") {
        thead {
            tr {
                th(ThScope.col) { span("visually-hidden") { +"Kind" } }
                th(ThScope.col, classes = "num") { +"Sent" }
                th(ThScope.col, classes = "num") { +"Received" }
            }
        }
        tbody {
            kinds.groupBy { (kind) -> kind.area }.forEach { (area, counts) ->
                tr("area") {
                    th(ThScope.colGroup) {
                        colSpan = "3"
                        +area.label.replaceFirstChar { it.uppercase() }
                    }
                }
                for ((kind, count) in counts) {
                    tr {
                        td { if (kind.isKnown) +kind.name else code { +kind.name } }
                        td("num") { countText(count.sent, count.sentDeleted) }
                        td("num") { countText(count.received, count.receivedDeleted) }
                    }
                }
            }
        }
    }
}

private fun FlowContent.countText(count: Long, deleted: Long) {
    if (count == 0L) {
        +"—"
        return
    }
    +count.toString()
    if (deleted > 0) small { +if (deleted == count) " all deleted" else " $deleted deleted" }
}

private fun TBODY.eventRow(event: AccountEvent, clock: String) {
    tr("event") {
        timeCell(event.atMillis, clock)
        when (event) {
            is AccountEvent.SyncedDataDeleted -> td("name web") { +"Web page" }
            is AccountEvent.Linked -> deviceCell(event.device)
            is AccountEvent.Removed -> deviceCell(event.device)
        }
        td("what") {
            colSpan = "2"
            +when (event) {
                is AccountEvent.Linked -> "Linked to the account"
                is AccountEvent.Removed -> when {
                    event.byUsername != null -> "Removed on the web page by ${event.byUsername}"
                    event.byDevice?.id == event.device.id -> "Disconnected from the account"
                    else -> "Removed by ${event.byDevice?.name}"
                }
                is AccountEvent.SyncedDataDeleted ->
                    "${event.byUsername} deleted the synced data, which removed every device"
            }
        }
    }
}

private fun TR.timeCell(atMillis: Long, clock: String) {
    td("at") {
        time {
            attributes["datetime"] = Instant.ofEpochMilli(atMillis).toString()
            +clock
        }
    }
}

private fun TR.deviceCell(device: ActivityDevice) {
    td("name") {
        +device.name
        if (device.isRemoved) span("tag muted") { +"removed" }
    }
}

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)
private val DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH)
