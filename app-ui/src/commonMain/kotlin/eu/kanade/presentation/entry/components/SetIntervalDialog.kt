package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.list.SelectRow
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.ui.di.LocalAppUiGraph
import eu.kanade.presentation.entry.updates.entryReleaseEstimateText
import eu.kanade.tachiyomi.source.entry.EntryType
import tachiyomi.domain.entry.service.nextupdate.ExpectedRelease
import tachiyomi.domain.entry.service.nextupdate.FetchInterval
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Explains when the entry is expected to update next; debug builds can also set a custom interval. */
@Composable
fun SetIntervalDialog(
    interval: Int,
    release: ExpectedRelease?,
    entryType: EntryType? = null,
    onDismissRequest: () -> Unit,
    onValueChanged: ((Int) -> Unit)? = null,
) {
    var selectedInterval by rememberSaveable { mutableIntStateOf(if (interval < 0) -interval else 0) }

    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.entry_updates_release_estimate),
        confirm = DialogAction(stringResource(MR.strings.action_save), onClick = {
            onValueChanged?.invoke(selectedInterval)
            onDismissRequest()
        }),
        dismiss = DialogAction(stringResource(MR.strings.action_cancel), onDismissRequest),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s)) {
            Text(entryReleaseEstimateText(interval, release, entryType))

            if (onValueChanged != null && LocalAppUiGraph.current.entryUpdateIntervalAvailability.isOffered) {
                val default = stringResource(MR.strings.label_default)
                SelectRow(
                    label = stringResource(MR.strings.manga_interval_custom_amount),
                    options = (0..FetchInterval.MAX_INTERVAL).map { days -> if (days == 0) default else "$days" },
                    selectedIndex = selectedInterval,
                    onSelect = { selectedInterval = it },
                )
            }
        }
    }
}
