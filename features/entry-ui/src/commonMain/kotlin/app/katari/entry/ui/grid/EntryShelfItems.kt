package app.katari.entry.ui.grid

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import app.katari.entry.ui.cover.EntryCover
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.content.CoverLettering
import app.katari.presentation.kit.control.SelectionMark
import app.katari.presentation.kit.surface.BookSpine
import app.katari.presentation.kit.surface.ShelfBook
import app.katari.presentation.kit.surface.SpineCover
import app.katari.presentation.kit.theme.KatariTheme
import coil3.compose.AsyncImage
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.domain.entry.model.EntryCover as EntryCoverModel

/**
 * An entry on a shelf by its spine: its title over a strip of its cover, or over the theme's colours where it has none.
 * [foot] is the one thing that stands under the title, such as the unread count, and a check mark takes its place while
 * the entry is [isSelected]. A [faded] entry recedes, and [status] says to a screen reader why.
 */
@Composable
fun EntrySpineItem(
    coverData: EntryCoverModel,
    title: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    faded: Boolean = false,
    status: String? = null,
    foot: (@Composable () -> Unit)? = null,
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

/** An entry on a shelf that faces out, showing its whole cover with what a grid's cover has on it. */
@Composable
fun EntryFacingItem(
    coverData: EntryCoverModel,
    title: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    isSelected: Boolean = false,
    coverType: EntryCover = EntryCover.Book,
    coverContentScale: ContentScale = ContentScale.Crop,
    coverBadgeStart: @Composable (RowScope.() -> Unit)? = null,
    coverBadgeEnd: @Composable (RowScope.() -> Unit)? = null,
    onClickContinueReading: (() -> Unit)? = null,
    continueReadingProgress: Float? = null,
    continueReadingContentDescription: StringResource = MR.strings.action_resume,
    selectionMode: Boolean = false,
) {
    val badgesHeight = remember { mutableIntStateOf(0) }
    ShelfBook(
        title = title,
        onClick = onClick,
        modifier = modifier,
        selected = isSelected,
        onLongClick = onLongClick,
        facingRatio = coverType.ratio,
    ) {
        EntryGridCover(
            coverType = coverType,
            cover = {
                coverType(
                    modifier = Modifier.fillMaxWidth(),
                    data = coverData,
                    title = title,
                    contentScale = coverContentScale,
                    lettering = CoverLettering.Title(
                        head = badgesHeight,
                        foot = EntryGridMetrics.drawnTitleFoot(
                            resumeButton = ResumeButtonSize.Large.takeIf { onClickContinueReading != null },
                            hasSubtitle = false,
                        ),
                    ),
                )
            },
            badgesStart = coverBadgeStart,
            badgesEnd = coverBadgeEnd,
            onBadgesPlaced = { badgesHeight.intValue = it },
            content = {
                coverTrailingAction(
                    selectionMode = selectionMode,
                    isSelected = isSelected,
                    onClickContinueReading = onClickContinueReading,
                    continueReadingProgress = continueReadingProgress,
                    continueReadingContentDescription = continueReadingContentDescription,
                    large = true,
                )?.invoke(
                    Modifier
                        .padding(KatariTheme.spacing.s)
                        .align(Alignment.BottomEnd),
                )
            },
        )
    }
}
