package app.katari.sync.server.web.page

import kotlinx.html.FlowContent
import kotlinx.html.time
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

/**
 * When something last synced, as the pages show it: "2 minutes ago", "yesterday", "5 days ago" within a week, its date
 * after that ("18 Nov", "26 Oct 2025"), and the exact time on hover. Written in the server's time zone; the script
 * rewrites the date and the exact time into the viewer's.
 */
internal fun FlowContent.syncTime(lastSeenMillis: Long, nowMillis: Long) {
    val ago = (nowMillis - lastSeenMillis).coerceAtLeast(0).milliseconds
    val seen = Instant.ofEpochMilli(lastSeenMillis).atZone(ZoneId.systemDefault())
    val isDate = ago >= RELATIVE_FOR
    time(if (isDate) "date" else null) {
        attributes["datetime"] = Instant.ofEpochMilli(lastSeenMillis).toString()
        attributes["title"] = EXACT.format(seen)
        +when {
            isDate -> (
                if (seen.year ==
                    Instant.ofEpochMilli(nowMillis).atZone(seen.zone).year
                ) {
                    DAY
                } else {
                    DATE
                }
                ).format(seen)
            ago.inWholeMinutes < 1 -> "just now"
            ago.inWholeHours < 1 -> plural(ago.inWholeMinutes, "minute") + " ago"
            ago.inWholeDays < 1 -> plural(ago.inWholeHours, "hour") + " ago"
            ago.inWholeDays < 2 -> "yesterday"
            else -> plural(ago.inWholeDays, "day") + " ago"
        }
    }
}

/**
 * When a backup was made, to the minute, which tells apart backups made the same day. Written in the server's time
 * zone; the script rewrites it into the viewer's.
 */
internal fun FlowContent.backupTime(madeAtMillis: Long) {
    val made = Instant.ofEpochMilli(madeAtMillis)
    time("exact") {
        attributes["datetime"] = made.toString()
        +EXACT.format(made.atZone(ZoneId.systemDefault()))
    }
}

/** How long a time reads as relative, before it shows as a date. */
private val RELATIVE_FOR = 7.days

// The same forms as katari.js writes for the viewer's time zone.
private val DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH)
private val DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
private val EXACT = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)
