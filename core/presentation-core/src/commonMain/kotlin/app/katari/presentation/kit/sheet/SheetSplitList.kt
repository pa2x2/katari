package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.layout.RowList
import app.katari.presentation.kit.layout.RowListScope

/**
 * A sheet's list in two parts, such as a filter's types and stores beside its long list of languages. In a sheet with
 * two columns of rows the parts sit side by side, each scrolling on its own and keeping its rows to one column; in a
 * one-column sheet [start] is followed by [end] in one list. [fastScroll] gives the list holding [end] a draggable
 * thumb, for a long part such as every source by language.
 */
@Composable
fun SheetSplitList(
    start: RowListScope.() -> Unit,
    end: RowListScope.() -> Unit,
    modifier: Modifier = Modifier,
    fastScroll: Boolean = false,
) {
    if (LocalSheetColumns.current < 2) {
        RowList(modifier = modifier, fastScroll = fastScroll) {
            start()
            end()
        }
        return
    }
    CompositionLocalProvider(LocalSheetColumns provides 1) {
        Row(modifier = modifier, verticalAlignment = Alignment.Top) {
            RowList(modifier = Modifier.weight(1f), content = start)
            RowList(modifier = Modifier.weight(1f), fastScroll = fastScroll, content = end)
        }
    }
}

/**
 * A sheet's list of things to pick from beside what the picked one holds, such as sources beside the feeds the chosen
 * source offers. In a sheet with two columns of rows [detail] sits beside [list], each scrolling on its own; in a
 * one-column sheet only [list] shows, told by `detailBeside` being false, and it shows the picked one's rows itself,
 * such as under the source row it unfolds.
 */
@Composable
fun SheetListDetail(
    list: RowListScope.(detailBeside: Boolean) -> Unit,
    detail: RowListScope.() -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalSheetColumns.current < 2) {
        RowList(modifier = modifier) { list(false) }
        return
    }
    CompositionLocalProvider(LocalSheetColumns provides 1) {
        Row(modifier = modifier, verticalAlignment = Alignment.Top) {
            RowList(modifier = Modifier.weight(1f)) { list(true) }
            RowList(modifier = Modifier.weight(1f), content = detail)
        }
    }
}

/**
 * A sheet's list beside a summary of what it makes, such as a merge's titles in order beside the merged entry they make
 * and its chapter list. In a sheet with two columns of rows [list] takes the wider share at the start and [summary] sits beside it, followed by
 * [preview], which shows the result in more detail; in a one-column sheet [summary] leads [list] in one list and
 * [preview] is left out. [state] is the state of the list holding [list].
 */
@Composable
fun SheetSummaryList(
    list: RowListScope.() -> Unit,
    summary: RowListScope.() -> Unit,
    preview: RowListScope.() -> Unit,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
) {
    if (LocalSheetColumns.current < 2) {
        RowList(modifier = modifier, state = state) {
            summary()
            list()
        }
        return
    }
    CompositionLocalProvider(LocalSheetColumns provides 1) {
        Row(modifier = modifier, verticalAlignment = Alignment.Top) {
            // The list is what the sheet is worked in, so it takes the larger share; its rows carry controls
            RowList(modifier = Modifier.weight(LIST_SHARE), state = state, content = list)
            RowList(modifier = Modifier.weight(1f - LIST_SHARE)) {
                summary()
                preview()
            }
        }
    }
}

private const val LIST_SHARE = 0.6f
