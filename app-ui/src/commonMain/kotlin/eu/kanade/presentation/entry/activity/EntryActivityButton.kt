package eu.kanade.presentation.entry.activity

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalLocale
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Timer
import app.katari.presentation.kit.button.ActionButton
import app.katari.presentation.kit.theme.ContentTone
import eu.kanade.domain.ui.bestDateTimePattern
import eu.kanade.presentation.more.stats.components.rememberStatisticsDurationFormatter
import tachiyomi.domain.statistics.entry.EntryActivitySummary
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import java.text.SimpleDateFormat
import java.util.Date

/** A title's activity in its action row, the time spent on it and since when; opens [EntryActivitySheet]. */
@Composable
fun EntryActivityButton(
    summary: EntryActivitySummary,
    onClick: () -> Unit,
) {
    val formatDuration = rememberStatisticsDurationFormatter()
    val locale = LocalLocale.current.platformLocale
    val started = remember(summary.startedAtEpochMillis, locale) {
        summary.startedAtEpochMillis?.let {
            SimpleDateFormat(bestDateTimePattern(locale, "MMMyyyy"), locale).format(Date(it))
        }
    }
    ActionButton(
        label = listOfNotNull(
            formatDuration(summary.totalDurationMillis),
            started?.let { stringResource(MR.strings.entry_activity_since, it) },
        ).joinToString(" · "),
        icon = MaterialSymbols.Rounded.Timer,
        tone = ContentTone.Primary,
        onClick = onClick,
    )
}
