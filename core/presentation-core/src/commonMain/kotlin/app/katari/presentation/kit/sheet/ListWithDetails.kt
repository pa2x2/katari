package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.layout.RowList

/**
 * A list of things to pick from with the details of one of them, such as the translation engines and what one of them
 * does with the text it is given. In a sheet with two columns of rows, [details] sit in a pane beside [list] and the
 * `DetailsSheet` it draws shows in that pane; `detailsBeside` then tells both to show the details of the item picked so
 * far before any is asked for. Elsewhere only [list] shows, and [details] opens its `DetailsSheet` over it when asked.
 */
@Composable
fun ListWithDetails(
    list: @Composable (detailsBeside: Boolean) -> Unit,
    details: @Composable (detailsBeside: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalSheetColumns.current < 2) {
        Box(modifier = modifier) { list(false) }
        details(false)
        return
    }
    CompositionLocalProvider(LocalSheetColumns provides 1) {
        Row(modifier = modifier, verticalAlignment = Alignment.Top) {
            Box(modifier = Modifier.weight(1f)) { list(true) }
            RowList(modifier = Modifier.weight(1f)) {
                item(key = "details") {
                    CompositionLocalProvider(LocalDetailsInPane provides true) { details(true) }
                }
            }
        }
    }
}
