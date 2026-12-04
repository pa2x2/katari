package app.katari.presentation.kit.layout

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.sheet.LocalDetailsInPane
import app.katari.presentation.kit.sheet.LocalSheetColumns
import app.katari.presentation.kit.sheet.LocalSheetForm
import app.katari.presentation.kit.window.currentWindowLayout

/**
 * A list of things to pick from with the details of one of them, such as the translation engines and what one of them
 * does with the text it is given. Where there is room, in a sheet with two columns of rows or on a screen with two
 * panes (whose frame is `ScreenFrame.ListDetail`), [details] sit in a pane beside [list], and the `DetailsSheet` it
 * draws shows in that pane; `detailsBeside` then tells both to show the details of the item picked so far before any
 * is asked for. Elsewhere only [list] shows, and [details] opens its `DetailsSheet` over it when asked to.
 */
@Composable
fun ListWithDetails(
    list: @Composable (detailsBeside: Boolean) -> Unit,
    details: @Composable (detailsBeside: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val detailsPane = @Composable {
        RowList {
            item(key = "details") {
                CompositionLocalProvider(LocalDetailsInPane provides true) { details(true) }
            }
        }
    }
    when {
        LocalSheetForm.current != null && LocalSheetColumns.current >= 2 -> {
            CompositionLocalProvider(LocalSheetColumns provides 1) {
                Row(modifier = modifier, verticalAlignment = Alignment.Top) {
                    Box(modifier = Modifier.weight(1f)) { list(true) }
                    Box(modifier = Modifier.weight(1f)) { detailsPane() }
                }
            }
        }
        LocalSheetForm.current == null && currentWindowLayout().usesTwoPanes -> {
            TwoPanes(start = { list(true) }, end = { detailsPane() }, modifier = modifier)
        }
        else -> {
            Box(modifier = modifier) { list(false) }
            details(false)
        }
    }
}
