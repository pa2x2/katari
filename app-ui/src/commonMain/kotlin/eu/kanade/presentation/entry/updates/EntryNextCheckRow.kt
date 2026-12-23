package eu.kanade.presentation.entry.updates

import androidx.compose.runtime.Composable
import app.katari.library.update.planning.NextAutomaticCheck
import app.katari.presentation.kit.list.SettingsRow
import eu.kanade.presentation.library.update.labelRes
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.presentation.util.rememberCurrentTime
import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import kotlin.time.Duration.Companion.minutes

/** When automatic updates check the entry next, or why they don't; [onClick] opens their schedule. */
@Composable
internal fun EntryNextCheckRow(nextCheck: NextAutomaticCheck, release: ExpectedRelease?, onClick: () -> Unit) {
    SettingsRow(
        title = stringResource(MR.strings.entry_updates_next_check),
        subtitle = nextCheckText(nextCheck, release),
        opensPage = true,
        onClick = onClick,
    )
}

@Composable
private fun nextCheckText(nextCheck: NextAutomaticCheck, release: ExpectedRelease?): String = when (nextCheck) {
    NextAutomaticCheck.Off -> stringResource(MR.strings.library_updates_automatic_off)
    is NextAutomaticCheck.Never ->
        stringResource(MR.strings.upcoming_not_checked, stringResource(nextCheck.reason.labelRes))
    is NextAutomaticCheck.At -> {
        val time = nextCheck.time
        // An update that is due can still wait, such as for Wi-Fi or an update of another profile
        val isDue = rememberCurrentTime(every = 1.minutes, since = time) >= time - 1.minutes
        when {
            isDue -> stringResource(MR.strings.manga_interval_expected_update_soon)
            nextCheck.waitsForRelease && release is ExpectedRelease.On -> stringResource(
                MR.strings.entry_updates_next_check_near_release,
                relativeTimeSpanString(time.toEpochMilliseconds()),
            )
            else -> relativeTimeSpanString(time.toEpochMilliseconds())
        }
    }
}
