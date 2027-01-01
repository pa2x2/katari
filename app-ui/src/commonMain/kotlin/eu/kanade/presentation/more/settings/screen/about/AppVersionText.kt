package eu.kanade.presentation.more.settings.screen.about

import app.katari.appupdate.check.shownVersion
import app.katari.ui.buildinfo.AppBuild
import app.katari.ui.buildinfo.AppBuildType
import eu.kanade.tachiyomi.util.lang.toDateTimestampString
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import tachiyomi.i18n.text.joinToLine
import java.time.format.DateTimeFormatter
import kotlin.time.Instant

/** @param buildDateTimeFormat appends the build time in this format, or null to leave it out. */
fun AppBuild.versionText(buildDateTimeFormat: DateTimeFormatter? = null): String {
    val version = when (type) {
        AppBuildType.Debug -> "Debug $commitSha"
        AppBuildType.Preview -> "Beta r$commitCount ($commitSha)"
        AppBuildType.Release -> "${if (isNightly) "Nightly" else "Stable"} ${shownVersion(versionName)}"
    }
    return joinToLine(version, buildDateTimeFormat?.let(::formattedBuildTime))
}

fun AppBuild.formattedBuildTime(dateTimeFormat: DateTimeFormatter): String {
    return try {
        Instant.parse(buildTime)
            .toLocalDateTime(TimeZoneContext.System.currentTimeZone())
            .toDateTimestampString(dateTimeFormat)
    } catch (_: Exception) {
        buildTime
    }
}
