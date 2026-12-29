package eu.kanade.tachiyomi.ui.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.interactions.merge.EntryMergeRejection
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.Dialog
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.entry.entryTypePresentation
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * What the refused-merge dialog says about [this]; null for a refusal a library selection can't run into, which the
 * dialog doesn't explain.
 */
internal val EntryMergeRejection.mergeRefusedMessage: StringResource?
    get() = when (this) {
        EntryMergeRejection.MIXED_ENTRY_TYPES -> MR.strings.merge_refused_kinds
        EntryMergeRejection.MULTIPLE_EXISTING_GROUPS -> MR.strings.merge_refused_merged_entries
        EntryMergeRejection.MULTIPLE_SOURCE_GROUPS -> MR.strings.merge_refused_source_lists
        else -> null
    }

/**
 * Says why the selected titles can't be merged and lists the ones in the way. For titles of another kind it offers to
 * deselect them, which leaves a selection that can be merged.
 */
@Composable
internal fun MergeRefusedDialog(
    dialog: LibraryViewModel.Dialog.MergeRefused,
    onDismissRequest: () -> Unit,
    onDeselect: () -> Unit,
) {
    val message = dialog.reason.mergeRefusedMessage ?: return
    val mixedKinds = dialog.reason == EntryMergeRejection.MIXED_ENTRY_TYPES
    Dialog(
        onDismissRequest = onDismissRequest,
        title = stringResource(MR.strings.merge_refused_title),
        confirm = if (mixedKinds) {
            DialogAction(stringResource(MR.strings.merge_refused_deselect), onDeselect)
        } else {
            DialogAction(stringResource(MR.strings.action_close), onDismissRequest)
        },
        dismiss = DialogAction(stringResource(MR.strings.action_close), onDismissRequest).takeIf { mixedKinds },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(KatariTheme.spacing.m)) {
            Text(text = stringResource(message), role = TextRole.Body, tone = ContentTone.Secondary)
            val state = rememberLazyListState()
            DialogScrollEdges(state) {
                RowList(state = state) {
                    rowGroupItems(dialog.items, key = { it.key.toString() }) { item ->
                        RefusedTitleRow(item, showKind = mixedKinds)
                    }
                }
            }
        }
    }
}

@Composable
private fun RefusedTitleRow(item: LibraryItem, showKind: Boolean) {
    CoverRow(
        cover = {
            EntryCover.Book(
                data = item.entry,
                title = item.entry.displayTitle,
                modifier = Modifier.fillMaxSize(),
                frame = CoverFrame.Thumbnail,
            )
        },
    ) {
        Text(
            text = item.entry.displayTitle,
            role = TextRole.ItemTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val detail = when {
            showKind -> stringResource(item.entry.type.entryTypePresentation().displayNameLabel)
            item.isMerged -> pluralStringResource(
                MR.plurals.merge_target_titles,
                item.titleCount,
                item.titleCount,
            )
            else -> null
        }
        if (detail != null) Text(text = detail, role = TextRole.Supporting, maxLines = 1)
    }
}
