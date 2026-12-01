package app.katari.sync.server.web.page.activity

import app.katari.sync.protocol.device.DeviceId
import io.ktor.http.Parameters
import io.ktor.http.formUrlEncode

/**
 * What the Activity page shows: one [device]'s or every device's, one [area]'s kinds or all, and only what happened
 * before [beforeMillis] when the visitor asked for older rows. Read from the page's address, which its filter form
 * and Show older link write.
 */
internal data class ActivityFilter(val device: DeviceId?, val area: ActivityArea?, val beforeMillis: Long?) {
    /** This filter's address on the page at [path]. */
    fun path(path: String): String {
        val query = listOfNotNull(
            device?.let { DEVICE to it.value.toString() },
            area?.let { DATA to it.slug },
            beforeMillis?.let { BEFORE to it.toString() },
        ).formUrlEncode()
        return if (query.isEmpty()) path else "$path?$query"
    }

    companion object {
        const val DEVICE = "device"
        const val DATA = "data"
        private const val BEFORE = "before"

        fun from(parameters: Parameters) = ActivityFilter(
            device = parameters[DEVICE]?.toLongOrNull()?.let(::DeviceId),
            area = ActivityArea.bySlug(parameters[DATA]),
            beforeMillis = parameters[BEFORE]?.toLongOrNull(),
        )
    }
}
