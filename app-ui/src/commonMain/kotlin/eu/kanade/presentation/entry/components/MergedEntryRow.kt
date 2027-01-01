package eu.kanade.presentation.entry.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.entry.entryTypePresentation
import eu.kanade.tachiyomi.ui.entry.members.MergedEntrySummary
import tachiyomi.i18n.*
import tachiyomi.i18n.text.joinToLine
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource

/**
 * On a title opened on its own, the merged entry it belongs to, led by its cover as the entry it opens is: its name,
 * how many titles and chapters it holds, and the [titleChapterCount] chapters this title brings to it.
 */
@Composable
internal fun MergedEntryRow(
    mergedEntry: MergedEntrySummary,
    titleChapterCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entry = mergedEntry.entry
    val childCountPlural = entry.type.entryTypePresentation().childCountPlural
    RowGroup(
        rows = listOf {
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
                Text(
                    text = entry.displayTitle,
                    role = TextRole.ItemTitle,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOf(
                        stringResource(MR.strings.label_merged_entry),
                        pluralStringResource(
                            MR.plurals.merge_target_titles,
                            mergedEntry.titleCount,
                            mergedEntry.titleCount,
                        ),
                        pluralStringResource(childCountPlural, mergedEntry.chapterCount, mergedEntry.chapterCount),
                    ).joinToLine(),
                    role = TextRole.Supporting,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        MR.strings.merged_entry_title_adds,
                        pluralStringResource(childCountPlural, titleChapterCount, titleChapterCount),
                    ),
                    role = TextRole.Supporting,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        },
        modifier = modifier.padding(vertical = KatariTheme.spacing.s),
    )
}
