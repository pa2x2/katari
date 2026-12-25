package eu.kanade.presentation.entry.single

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.button.Button
import app.katari.presentation.kit.button.ButtonStyle
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.MessageRow
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.coverShelfWidth
import app.katari.presentation.kit.list.RowGroupGap
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupItem
import app.katari.presentation.kit.list.RowGroupPosition
import app.katari.presentation.kit.progress.LoadingIndicator
import app.katari.presentation.kit.theme.KatariTheme
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntriesProblem
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntriesUi
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntryRow
import eu.kanade.tachiyomi.ui.entry.related.RelatedEntryShelf
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Related titles under a single title, a shelf for each group its source names; nothing until they are known. */
@Composable
internal fun SingleTitleRelatedShelves(related: RelatedEntriesUi) {
    val success = related.success
    Column {
        when {
            success != null -> success.groups.forEach { group ->
                RowGroupGap()
                RelatedEntryShelf(
                    group = group,
                    coverWidth = coverShelfWidth(related.coverSize),
                    sourceItemOrientation = success.sourceItemOrientation,
                    marks = related.marks,
                    entryState = related.entryState,
                    onEntryClick = related.onEntryClick,
                )
            }
            related.problem != null -> {
                RowGroupGap()
                RelatedProblem(related.problem, related.onRetry)
            }
        }
    }
}

/** What stands beside a single title in a wide window: its first pages, then related titles as rows. */
@Composable
internal fun SingleTitleSidePane(
    pages: SingleTitlePages?,
    related: RelatedEntriesUi?,
    contentPadding: PaddingValues,
) {
    val success = related?.success
    RowList(modifier = Modifier.fillMaxHeight(), contentPadding = contentPadding) {
        if (pages != null) {
            item(key = "pages") {
                Column {
                    RowGroupHeader(text = stringResource(MR.strings.entry_preview))
                    PagesGrid(pages)
                    if (related != null) RowGroupGap()
                }
            }
        }
        when {
            related == null -> Unit
            success != null -> success.groups.forEachIndexed { groupIndex, group ->
                item(key = "related-header-$groupIndex") {
                    Column {
                        if (groupIndex > 0) RowGroupGap()
                        RowGroupHeader(text = group.title ?: stringResource(MR.strings.related_entries))
                    }
                }
                itemsIndexed(group.entries, key = { _, entry -> "related-$groupIndex-${entry.id}" }) { index, entry ->
                    RowGroupItem(position = RowGroupPosition.of(index, group.entries.size)) {
                        RelatedEntryRow(
                            initialEntry = entry,
                            sourceItemOrientation = success.sourceItemOrientation,
                            marks = related.marks,
                            entryState = related.entryState,
                            onEntryClick = related.onEntryClick,
                        )
                    }
                }
            }
            related.problem != null -> item(key = "related-problem") {
                RelatedProblem(related.problem, related.onRetry)
            }
            else -> item(key = "related-loading") {
                Column {
                    RowGroupHeader(text = stringResource(MR.strings.related_entries))
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(KatariTheme.spacing.l),
                        contentAlignment = Alignment.Center,
                    ) { LoadingIndicator() }
                }
            }
        }
    }
}

@Composable
private fun RelatedProblem(problem: RelatedEntriesProblem, onRetry: () -> Unit) {
    Column {
        RowGroupHeader(text = stringResource(MR.strings.related_entries))
        RowGroupItem(position = RowGroupPosition.Alone) {
            MessageRow(message = { Text(problem.message) }, modifier = Modifier.fillMaxWidth()) {
                Button(label = stringResource(MR.strings.action_retry), onClick = onRetry, style = ButtonStyle.Text)
                problem.fix?.let { Button(label = it.label, onClick = it.onClick, style = ButtonStyle.Text) }
            }
        }
    }
}
