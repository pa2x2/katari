package eu.kanade.presentation.library.update.report.components

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Refresh
import app.katari.library.update.report.LibraryUpdateReport
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import eu.kanade.presentation.library.update.report.LibraryUpdateReportActions
import eu.kanade.presentation.library.update.report.failingSourceItems
import eu.kanade.tachiyomi.ui.library.update.report.LibraryUpdateReportViewModel
import tachiyomi.domain.entry.model.Entry
import tachiyomi.domain.library.update.model.EntryUpdateOutcome
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The entries checked on their own since the update, in one card where each says what came of it. */
internal fun LazyListScope.checkedSeparatelySection(
    separate: LibraryUpdateReport.CheckedSeparately,
    state: LibraryUpdateReportViewModel.State.Ready,
    actions: LibraryUpdateReportActions,
) {
    val sourceNameOf = { entry: Entry -> state.sourceNames[entry.source] }
    val sharedFailure = separate.sharedFailure
    val sharedRows = if (sharedFailure != null) 1 else 0
    val collapsedRows = sharedRows + separate.failingSources.size
    val cardSize = collapsedRows + separate.items.size + if (separate.noChanges.isEmpty()) 0 else 1

    val retriedSources = separate.failingSources.filterNot { it.isFailingRepeatedly }
    val retriedItems = separate.items
        .filter { it.status.outcome == EntryUpdateOutcome.FAILED && !it.status.isFailingRepeatedly }
    item(key = "header-separate") {
        ReportSectionHeader(
            icon = MaterialSymbols.Rounded.Refresh,
            title = MR.strings.library_update_report_checked_separately,
            count = separate.count,
            // A single row already retries everything it stands for.
            trailing = if (sharedRows + retriedSources.size + retriedItems.size > 1) {
                {
                    RetryAllButton(
                        onClick = {
                            val failed = sharedFailure?.items.orEmpty() + retriedSources.flatMap { it.items } +
                                retriedItems
                            actions.onRetry(failed.map { it.entry })
                        },
                    )
                }
            } else {
                null
            },
        )
    }
    if (sharedFailure != null) {
        item(key = "separate-shared") {
            RowGroupItem(position = RowGroupPosition.of(0, cardSize)) {
                SharedFailureGroup(failure = sharedFailure, sourceNameOf = sourceNameOf, actions = actions)
            }
        }
    }
    failingSourceItems("separate", separate.failingSources, cardSize, state, actions, offset = sharedRows)
    itemsIndexed(separate.items, key = { _, it -> "separate-${it.entry.id}" }) { index, item ->
        RowGroupItem(position = RowGroupPosition.of(collapsedRows + index, cardSize)) {
            CheckedSeparatelyRow(item, state, actions)
        }
    }
    if (separate.noChanges.isNotEmpty()) {
        item(key = "separate-no-changes") {
            RowGroupItem(position = RowGroupPosition.of(cardSize - 1, cardSize)) {
                var expanded by rememberSaveable { mutableStateOf(false) }
                CollapsibleGroup(
                    title = stringResource(MR.strings.library_update_report_no_changes),
                    items = separate.noChanges,
                    expanded = expanded,
                    onToggle = { expanded = !expanded },
                    sourceNameOf = sourceNameOf,
                    onClickEntry = actions.onClickEntry,
                )
            }
        }
    }
}

@Composable
private fun CheckedSeparatelyRow(
    item: LibraryUpdateReport.Item,
    state: LibraryUpdateReportViewModel.State.Ready,
    actions: LibraryUpdateReportActions,
) {
    val sourceName = state.sourceNames[item.entry.source]
    when (item.status.outcome) {
        EntryUpdateOutcome.FAILED -> if (item.status.isFailingRepeatedly) {
            FailingRepeatedlyRow(item, state, actions)
        } else {
            FailedRow(item, sourceName, actions)
        }
        EntryUpdateOutcome.NEW_CHAPTERS -> NewChaptersRow(
            item = item,
            chapters = state.newChapters[item.entry.id].orEmpty(),
            sourceName = sourceName,
            onClickEntry = actions.onClickEntry,
            onOpenChapter = actions.onOpenChapter,
        )
        else -> ReportRow(
            entry = item.entry,
            title = item.entry.title,
            subtitle = stringResource(MR.strings.library_update_report_no_changes),
            sourceName = sourceName,
            onClick = { actions.onClickEntry(item.entry) },
        )
    }
}
