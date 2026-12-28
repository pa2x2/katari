package app.katari.upcoming.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.TextRole
import eu.kanade.presentation.library.update.labelRes
import tachiyomi.domain.library.model.LibraryItem
import tachiyomi.domain.library.update.model.EntryUpdateDecisionReason
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.entry.model.EntryCover as DomainEntryCover

/** @param notCheckedReason why the next automatic update would leave the title out, if it would. */
@Composable
fun UpcomingItem(
    upcoming: LibraryItem,
    notCheckedReason: EntryUpdateDecisionReason?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    CoverRow(
        cover = {
            EntryCover.Book(
                modifier = Modifier.fillMaxSize(),
                title = upcoming.title,
                frame = CoverFrame.Thumbnail,
                data = DomainEntryCover(
                    entryId = upcoming.entry.id,
                    sourceId = upcoming.sourceId,
                    isFavorite = upcoming.favorite,
                    url = upcoming.cover,
                    lastModified = upcoming.entry.coverLastModified,
                ),
            )
        },
        modifier = modifier,
        onClick = onClick,
    ) {
        Text(
            text = upcoming.title,
            role = TextRole.ItemTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (notCheckedReason != null) {
            Text(
                text = stringResource(MR.strings.upcoming_not_checked, stringResource(notCheckedReason.labelRes)),
                role = TextRole.Supporting,
                tone = ContentTone.Error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
