package eu.kanade.presentation.more.settings.screen.about

import app.katari.appupdate.check.ReleaseVersion
import app.katari.ui.buildinfo.AppBuild
import app.katari.ui.buildinfo.AppBuildType
import eu.kanade.tachiyomi.util.lang.toDateTimestampString
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Instant

/** @param buildDateTimeFormat appends the build time in this format, or null to leave it out. */
fun AppBuild.versionText(buildDateTimeFormat: DateTimeFormatter? = null): String {
    return when (type) {
        AppBuildType.Debug -> {
            "Debug $commitSha".let {
                if (buildDateTimeFormat != null) {
                    "$it (${formattedBuildTime(buildDateTimeFormat)})"
                } else {
                    it
                }
            }
        }
        AppBuildType.Preview -> {
            "Beta r$commitCount".let {
                if (buildDateTimeFormat != null) {
                    "$it ($commitSha, ${formattedBuildTime(buildDateTimeFormat)})"
                } else {
                    "$it ($commitSha)"
                }
            }
        }
        AppBuildType.Release -> {
            val channel = if (ReleaseVersion.parse(versionName)?.isPrerelease == true) "Pre-release" else "Stable"
            "$channel $versionName".let {
                if (buildDateTimeFormat != null) {
                    "$it (${formattedBuildTime(buildDateTimeFormat)})"
                } else {
                    it
                }
            }
        }
    }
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
