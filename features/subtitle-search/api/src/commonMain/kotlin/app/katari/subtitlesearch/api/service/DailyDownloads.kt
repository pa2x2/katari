package app.katari.subtitlesearch.api.service

import kotlin.time.Instant

/**
 * How many subtitles a service lets this device or account download a day.
 *
 * @property left null before the service told it today, such as before the first download of the day.
 * @property resetsAt when the count starts again; null when the service didn't say.
 */
data class DailyDownloads(
    val perDay: Int,
    val left: Int?,
    val resetsAt: Instant?,
)
