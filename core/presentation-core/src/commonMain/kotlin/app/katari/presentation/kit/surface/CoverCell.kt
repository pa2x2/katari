package app.katari.presentation.kit.surface

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.selection.secondaryClickAsLongClick
import app.katari.presentation.kit.selection.selectionWords
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A cell of a cover grid around a cover, which can be an [OpeningCover], and its title. [selected] fills the cell; its
 * corners are the cover's plus the cell's padding, so the fill stays concentric with the cover. A grid's columns come
 * from `coverGridCells`.
 * A screen reader says [title] first, from any part of the cell in view, so a cover whose title is scrolled past the
 * screen's edge still has a name; the title shown in [content] is hidden from it.
 */
@Composable
fun CoverCell(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    ProvideCoverStage { stage ->
        Surface(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = modifier.then(stage).secondaryClickAsLongClick(onLongClick).selectionWords(selected),
            container = if (selected) SurfaceContainer.Selected else SurfaceContainer.None,
            shape = KatariTheme.shapes.medium,
            focusPlace = FocusPlaceKind.ListItem,
        ) {
            Box(modifier = Modifier.padding(KatariTheme.spacing.xs)) {
                Box(Modifier.matchParentSize().semantics { contentDescription = title })
                content()
            }
        }
    }
}
