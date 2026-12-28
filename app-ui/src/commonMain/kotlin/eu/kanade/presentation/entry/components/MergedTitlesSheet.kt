package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.Badge
import app.katari.presentation.kit.content.BadgeTone
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.rowGroupItems
import app.katari.presentation.kit.sheet.Sheet
import app.katari.presentation.kit.sheet.SheetActions
import app.katari.presentation.kit.sheet.SheetHeader
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.entry.merge.MergedTitle
import kotlinx.collections.immutable.ImmutableList
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The titles merged entry [entryTitle] holds, to look at and open rather than edit: each with its source, chapters and
 * unread, the Root ([targetId]) marked. Selecting a title opens it on its own; changing the merge is Manage merge's job.
 */
@Composable
fun MergedTitlesSheet(
    entryTitle: String,
    entryType: EntryType,
    targetId: Long,
    titles: ImmutableList<MergedTitle>,
    onOpenTitle: (Long) -> Unit,
    onManageMerge: () -> Unit,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Sheet(onDismissRequest = onDismissRequest, modifier = modifier) {
        Column {
            SheetHeader(title = stringResource(MR.strings.merge_titles_title), subtitle = entryTitle)
            RowList(modifier = Modifier.weight(1f, fill = false)) {
                rowGroupItems(titles, key = { it.member.id }) { title ->
                    MergedTitleRow(
                        title = title,
                        isTarget = title.member.id == targetId,
                        entryType = entryType,
                        onClick = { onOpenTitle(title.member.id) },
                    )
                }
            }
            SheetActions(
                confirm = null,
                neutral = DialogAction(stringResource(MR.strings.action_manage_merge), onManageMerge),
            )
        }
    }
}

@Composable
private fun MergedTitleRow(
    title: MergedTitle,
    isTarget: Boolean,
    entryType: EntryType,
    onClick: () -> Unit,
) {
    val entry = title.member.entry
    CoverRow(
        cover = {
            EntryCover.Book(
                data = entry,
                title = entry.displayTitle,
                modifier = Modifier.fillMaxSize(),
                frame = CoverFrame.Thumbnail,
            )
        },
        onClick = onClick,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(KatariTheme.spacing.s),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Whole, as titles of one merge often differ only at the end, such as a season's number
            Text(
                text = title.member.title,
                modifier = Modifier.weight(1f, fill = false),
                role = TextRole.ItemTitle,
            )
            if (isTarget) Badge(text = stringResource(MR.strings.label_target), tone = BadgeTone.Primary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (title.member.isSourceMissing) MissingSourceSign()
            Text(
                text = title.member.subtitle,
                role = TextRole.Supporting,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = chapterCountSummary(
                sourceName = null,
                childCount = title.chapterCount,
                unreadCount = title.unreadCount,
                entryType = entryType,
            ),
            role = TextRole.Supporting,
            maxLines = 1,
        )
    }
}
