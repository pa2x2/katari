package app.katari.entry.ui.grid

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import app.katari.presentation.kit.button.ResumeButton
import app.katari.presentation.kit.button.ResumeButtonSize
import app.katari.presentation.kit.control.SelectionMark
import app.katari.presentation.kit.theme.KatariTheme
import dev.icerock.moko.resources.StringResource
import tachiyomi.presentation.core.i18n.stringResource

/** What a cover has in its trailing corner, and how wide that is, for what lies beside it. */
class CoverTrailingAction(val width: Dp, val content: @Composable (Modifier) -> Unit)

/**
 * The action at the cover's trailing corner: while selecting it shows whether the item is selected, replacing the
 * resume button so a tap meant to select can't open the entry.
 */
@Composable
fun coverTrailingAction(
    selectionMode: Boolean,
    isSelected: Boolean,
    onClickContinueReading: (() -> Unit)?,
    continueReadingProgress: Float?,
    continueReadingContentDescription: StringResource,
    large: Boolean,
    onCover: Boolean = true,
): CoverTrailingAction? {
    if (selectionMode) {
        return CoverTrailingAction(KatariTheme.sizes.icon) { modifier ->
            SelectionMark(selected = isSelected, modifier = modifier, onMedia = onCover)
        }
    }
    if (onClickContinueReading == null) return null
    val size = if (large) ResumeButtonSize.Large else ResumeButtonSize.Small
    return CoverTrailingAction(size.button) { modifier ->
        ResumeButton(
            size = size,
            onClick = onClickContinueReading,
            contentDescription = stringResource(continueReadingContentDescription),
            modifier = modifier,
            progress = continueReadingProgress,
        )
    }
}
