package app.katari.entry.ui.grid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.katari.presentation.kit.button.ResumeButton
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.control.SelectionMark
import app.katari.presentation.kit.surface.BookSpine
import app.katari.presentation.kit.surface.ShelfBook
import app.katari.presentation.kit.surface.SpineCover
import coil3.compose.AsyncImage
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.entry.model.EntryCover as EntryCoverModel

/**
 * An entry on a shelf by its spine: its title over a strip of its cover, or over the theme's colours where it has none.
 * [foot] is what stands under the title, such as the unread count, with a resume button below it where there is
 * something to go on with. In [selectionMode] the button is gone, so a tap meant to select can't open the entry, and a
 * check mark takes the foot's place while the entry [isSelected]. A [faded] entry recedes, and [status] says to a screen
 * reader why.
 */
@Composable
fun EntrySpineItem(
    coverData: EntryCoverModel,
    title: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    selectionMode: Boolean = false,
    faded: Boolean = false,
    status: String? = null,
    foot: (@Composable () -> Unit)? = null,
    onClickContinueReading: (() -> Unit)? = null,
    continueReadingProgress: Float? = null,
) {
    var cover by remember { mutableStateOf(SpineCover.Loading) }
    ShelfBook(
        title = title,
        onClick = onClick,
        modifier = modifier,
        selected = isSelected,
        onLongClick = onLongClick,
        status = status,
    ) {
        BookSpine(
            title = title.ifBlank { stringResource(MR.strings.unknown_title) },
            cover = cover,
            faded = faded,
            foot = if (isSelected) {
                { SelectionMark(selected = true) }
            } else {
                foot
            },
            action = onClickContinueReading?.takeUnless { selectionMode }?.let { onContinue ->
                {
                    ResumeButton(
                        size = ResumeButtonSize.Small,
                        onClick = onContinue,
                        contentDescription = stringResource(MR.strings.action_resume),
                        progress = continueReadingProgress,
                    )
                }
            },
        ) { filter ->
            AsyncImage(
                model = coverData,
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                onLoading = { cover = SpineCover.Loading },
                onSuccess = { cover = SpineCover.Picture },
                onError = { cover = SpineCover.Plain },
                alignment = Alignment.CenterStart,
                contentScale = ContentScale.Crop,
                colorFilter = filter,
            )
        }
    }
}
