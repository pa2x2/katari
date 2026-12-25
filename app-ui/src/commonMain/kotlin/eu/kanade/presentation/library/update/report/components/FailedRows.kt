package eu.kanade.presentation.library.update.report.components

import androidx.compose.runtime.Composable
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.library.update.report.LibraryUpdateReport
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.chip.AssistChip
import eu.kanade.presentation.library.update.report.LibraryUpdateReportActions
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportViewModel
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/** An entry whose check failed once, which is worth another try. */
@Composable
internal fun FailedRow(item: LibraryUpdateReport.Item, sourceName: String?, actions: LibraryUpdateReportActions) {
    ReportRow(
        entry = item.entry,
        title = item.entry.title,
        sourceName = sourceName,
        subtitle = item.status.error ?: stringResource(MR.strings.unknown_error),
        isError = true,
        onClick = { actions.onClickEntry(item.entry) },
        trailing = {
            IconButton(
                icon = MaterialSymbols.Rounded.Refresh,
                contentDescription = stringResource(MR.strings.action_retry),
                onClick = { actions.onRetry(listOf(item.entry)) },
            )
        },
    )
}

/** An entry whose checks keep failing, with what may fix it. */
@Composable
internal fun FailingRepeatedlyRow(
    item: LibraryUpdateReport.Item,
    state: LibraryUpdateReportViewModel.State.Ready,
    actions: LibraryUpdateReportActions,
) {
    val webView = state.webViews[item.entry.id]
    val migration = state.migrations[item.entry.id]
    ReportRow(
        entry = item.entry,
        title = item.entry.title,
        sourceName = state.sourceNames[item.entry.source],
        subtitle = pluralStringResource(
            MR.plurals.library_update_report_failed_in_a_row,
            item.status.consecutiveFailures,
            item.status.error ?: stringResource(MR.strings.unknown_error),
            item.status.consecutiveFailures,
        ),
        isError = true,
        onClick = { actions.onClickEntry(item.entry) },
        actions = {
            ActionChips {
                val onMigrate = actions.onMigrate
                if (migration != null && onMigrate != null) {
                    AssistChip(
                        label = stringResource(MR.strings.action_migrate),
                        onClick = { onMigrate(listOf(migration)) },
                    )
                }
                val onWebView = actions.onWebView
                if (webView != null && onWebView != null) {
                    AssistChip(
                        label = stringResource(MR.strings.action_web_view),
                        onClick = { onWebView(item.entry, webView) },
                    )
                }
                PauseChip(
                    paused = item.entry.id in state.pausedEntryIds,
                    label = stringResource(MR.strings.action_pause),
                    onPausedChange = { actions.onSetPaused(item.entry, it) },
                )
            }
        },
    )
}
