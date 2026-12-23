package eu.kanade.presentation.entry.updates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import eu.kanade.presentation.components.absoluteDateText
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.presentation.util.LocalCurrentDate
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.math.absoluteValue
import kotlin.time.Clock

/** Days until [release], counted again each day it shows, or null when none is expected. */
@Composable
fun rememberDaysUntilRelease(release: ExpectedRelease?): Int? {
    return remember(release, LocalCurrentDate.current) {
        (release as? ExpectedRelease.On)?.let {
            Clock.System.now().daysUntil(it.at, TimeZoneContext.System.currentTimeZone()).coerceAtLeast(0)
        }
    }
}

/**
 * When the next release is expected and how often the entry seems to release, or when it last did.
 *
 * @param interval days between releases; negative when the user set it.
 */
@Composable
fun entryReleaseEstimateText(interval: Int, release: ExpectedRelease?, entryType: EntryType?): String {
    val vocabulary = entryType.entryTypePresentation().releaseEstimate
    val days = rememberDaysUntilRelease(release)
    return when (release) {
        null -> stringResource(vocabulary.none)
        is ExpectedRelease.Stopped -> {
            val lastRelease = release.lastReleaseAt.toLocalDateTime(TimeZoneContext.System.currentTimeZone()).date
            stringResource(vocabulary.stopped, absoluteDateText(lastRelease))
        }
        is ExpectedRelease.On -> {
            val every = pluralStringResource(MR.plurals.day, interval.absoluteValue, interval.absoluteValue)
            if (days == null || days == 0) {
                stringResource(vocabulary.expectedToday, every)
            } else {
                stringResource(vocabulary.expected, pluralStringResource(MR.plurals.day, days, days), every)
            }
        }
    }
}
