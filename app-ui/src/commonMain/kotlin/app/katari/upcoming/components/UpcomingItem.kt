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
import app.katari.upcoming.UpcomingTitle
import eu.kanade.presentation.library.update.labelRes
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun UpcomingItem(
    title: UpcomingTitle,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    CoverRow(
        cover = {
            EntryCover.Book(
                modifier = Modifier.fillMaxSize(),
                title = title.name,
                frame = CoverFrame.Thumbnail,
                data = title.cover,
            )
        },
        modifier = modifier,
        onClick = onClick,
    ) {
        Text(
            text = title.name,
            role = TextRole.ItemTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        title.notCheckedReason?.let { reason ->
            Text(
                text = stringResource(MR.strings.upcoming_not_checked, stringResource(reason.labelRes)),
                role = TextRole.Supporting,
                tone = ContentTone.Error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
