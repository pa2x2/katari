package eu.kanade.presentation.library.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.text.style.TextOverflow
import app.katari.entry.ui.cover.EntryCover
import app.katari.entry.ui.grid.coverTrailingAction
import app.katari.presentation.kit.content.BadgeGroup
import app.katari.presentation.kit.content.CoverFrame
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.list.CoverRow
import app.katari.presentation.kit.theme.TextRole
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*
import tachiyomi.domain.entry.model.EntryCover as EntryCoverModel

/**
 * An entry in a list display mode, set in a row group card by its list, with [subtitle], such as a feed release's chapter
 * and time, under its title. Every source's cover is cropped into the row's portrait thumbnail, as in Updates and
 * History.
 */
@Composable
fun EntryListItem(
    coverData: EntryCoverModel,
    title: String,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    badge: @Composable (RowScope.() -> Unit),
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    isSelected: Boolean = false,
    coverAlpha: Float = 1f,
    onClickContinueReading: (() -> Unit)? = null,
    continueReadingProgress: Float? = null,
    continueReadingContentDescription: StringResource = MR.strings.action_resume,
    selectionMode: Boolean = false,
) {
    CoverRow(
        cover = {
            EntryCover.Book(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(coverAlpha),
                data = coverData,
                title = title,
                frame = CoverFrame.Thumbnail,
            )
        },
        modifier = modifier,
        selected = isSelected,
        onClick = onClick,
        onLongClick = onLongClick,
        trailing = {
            BadgeGroup(content = badge)
            coverTrailingAction(
                selectionMode = selectionMode,
                isSelected = isSelected,
                onClickContinueReading = onClickContinueReading,
                continueReadingProgress = continueReadingProgress,
                continueReadingContentDescription = continueReadingContentDescription,
                large = false,
                onCover = false,
            )?.content?.invoke(Modifier)
        },
    ) {
        Text(
            text = title,
            role = TextRole.ItemTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (subtitle != null) {
            Text(text = subtitle, role = TextRole.Supporting, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
