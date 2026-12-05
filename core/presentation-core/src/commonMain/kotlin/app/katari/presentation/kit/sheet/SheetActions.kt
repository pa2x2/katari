package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.dialog.DialogAction
import app.katari.presentation.kit.dialog.DialogActions
import app.katari.presentation.kit.list.rowGroupEdgeInset
import app.katari.presentation.kit.theme.KatariTheme

/**
 * The buttons closing a sheet that asks for a decision, such as picking a value. They look like a dialog's
 * ([DialogActions]): [neutral] at the start, [dismiss] and [confirm] as a pair at the end. They keep to the edges of the
 * row group cards above them, so the buttons line up with the cards. In a sheet with two columns of rows, whose parts
 * sit side by side as halves (see [SheetSplitList]), the pair takes the last half, under the part beside the list.
 */
@Composable
fun SheetActions(
    confirm: DialogAction?,
    modifier: Modifier = Modifier,
    dismiss: DialogAction? = null,
    neutral: DialogAction? = null,
) {
    val edge = rowGroupEdgeInset()
    DialogActions(
        confirm = confirm,
        modifier = modifier.padding(horizontal = edge, vertical = KatariTheme.spacing.m),
        dismiss = dismiss,
        neutral = neutral,
        columns = if (LocalSheetColumns.current < 2) 1 else 2,
        columnGap = edge * 2,
    )
}
