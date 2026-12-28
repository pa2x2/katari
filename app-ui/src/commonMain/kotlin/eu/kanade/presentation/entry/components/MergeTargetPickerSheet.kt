package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.feedback.EmptyReason
import app.katari.presentation.kit.feedback.EmptyScreen
import app.katari.presentation.kit.field.SearchField
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.ScreenFrame
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.RowGroupHeader
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.source.entry.EntryType
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.domain.entry.model.DuplicateMatchReason
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Picks the library entry to merge a title with: the entries that look like the same work first ([likely], null while
 * they are looked for), then every other library entry of [entryType] ([others]), both narrowed by the search.
 */
@Composable
fun MergeTargetPickerSheet(
    title: String,
    subtitle: String,
    entryType: EntryType,
    query: String,
    likely: ImmutableList<LikelyMergeTarget>?,
    others: ImmutableList<MergeTarget>,
    onDismissRequest: () -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectTarget: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val presentation = entryType.entryTypePresentation()
    Sheet(onDismissRequest = onDismissRequest, frame = ScreenFrame.Wide, modifier = modifier, capHeight = true) {
        Column(modifier = Modifier.fillMaxWidth()) {
            SheetHeader(title = title, subtitle = subtitle)
            SearchField(
                query = query,
                onQueryChange = onQueryChange,
                placeholder = stringResource(MR.strings.action_search),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = KatariTheme.spacing.m, vertical = KatariTheme.spacing.s),
            )
            RowGroupNote(stringResource(presentation.mergeTargetsNoteLabel))
            if (likely?.isEmpty() == true && others.isEmpty()) {
                EmptyScreen(
                    message = stringResource(MR.strings.merge_target_picker_empty, query),
                    reason = EmptyReason.NoMatch,
                    modifier = Modifier.weight(1f, fill = false),
                )
            } else {
                RowList(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(vertical = KatariTheme.spacing.m),
                ) {
                    if (likely == null || likely.isNotEmpty()) {
                        item(key = "likely") { RowGroupHeader(stringResource(MR.strings.merge_target_picker_likely)) }
                    }
                    if (likely == null) {
                        item(key = "likely-checking") {
                            RowGroupNote(stringResource(MR.strings.duplicate_detection_checking))
                        }
                    } else {
                        rowGroupItems(likely, key = { "likely-${it.target.id}" }) { match ->
                            MergeTargetRow(
                                entry = match.target.entry,
                                reasons = match.reasons,
                                onClick = { onSelectTarget(match.target.id) },
                            )
                        }
                    }
                    if (others.isNotEmpty()) {
                        item(key = "all") { RowGroupHeader(stringResource(presentation.mergeTargetsAllLabel)) }
                        rowGroupItems(others, key = { it.id }) { target ->
                            MergeTargetRow(
                                entry = target.entry,
                                reasons = emptyList(),
                                onClick = { onSelectTarget(target.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MergeTargetRow(
    entry: MergeEditorEntry,
    reasons: List<DuplicateMatchReason>,
    onClick: () -> Unit,
) {
    CoverRow(
        cover = {
            EntryCover.Book(
                modifier = Modifier.fillMaxSize(),
                data = entry.coverData,
                title = entry.title,
                frame = CoverFrame.Thumbnail,
            )
        },
        onClick = onClick,
    ) {
        Text(
            text = entry.title,
            role = TextRole.ItemTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = mergeEditorSubtitle(entry),
            role = TextRole.Supporting,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (reasons.isNotEmpty()) {
            Text(
                text = reasons.label(),
                role = TextRole.Supporting,
                tone = ContentTone.Primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
