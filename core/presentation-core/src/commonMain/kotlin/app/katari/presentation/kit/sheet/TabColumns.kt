package app.katari.presentation.kit.sheet

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEachIndexed
import app.katari.presentation.kit.content.Text
import app.katari.presentation.kit.dialog.DialogScrollEdges
import app.katari.presentation.kit.focus.FocusArea
import app.katari.presentation.kit.focus.rememberFocusScroller
import app.katari.presentation.kit.list.rowGroupTextInset
import app.katari.presentation.kit.theme.KatariTheme
import app.katari.presentation.kit.theme.TextRole

/**
 * A tabbed sheet's pages side by side, each under its tab's title and scrolling on its own, for a panel wide enough
 * that every page gets [TabColumnMinWidth] (see [tabsFitAsColumns]). [rowEnd], such as the sheet's menu and close
 * button, sits at the panel's top end.
 */
@Composable
internal fun TabColumns(
    tabTitles: List<String>,
    rowEnd: @Composable RowScope.() -> Unit,
    content: @Composable ColumnScope.(page: Int) -> Unit,
) {
    val spacing = KatariTheme.spacing
    Box {
        Row {
            tabTitles.fastForEachIndexed { page, title ->
                val scroll = rememberScrollState()
                Column(modifier = Modifier.weight(1f).padding(top = spacing.l)) {
                    // Lined up with the group headings under it, and kept in place while the page scrolls
                    Text(
                        text = title,
                        role = TextRole.SectionTitle,
                        modifier = Modifier.padding(horizontal = rowGroupTextInset(), vertical = spacing.s),
                    )
                    // A page cut off by the panel's height has a line where it continues, as its rows may end on a gap
                    DialogScrollEdges(state = scroll, modifier = Modifier.weight(1f, fill = false)) {
                        FocusArea(scroller = rememberFocusScroller(scroll)) {
                            Column(modifier = Modifier.verticalScroll(scroll)) {
                                // A column is narrower than a row column, so its rows never wrap
                                CompositionLocalProvider(LocalSheetColumns provides 1) {
                                    content(page)
                                }
                            }
                        }
                    }
                }
            }
        }
        Row(modifier = Modifier.align(Alignment.TopEnd).padding(spacing.s), content = rowEnd)
    }
}

/** Whether [tabCount] pages fit side by side across [width], each at least [TabColumnMinWidth] wide. */
internal fun tabsFitAsColumns(tabCount: Int, width: Dp): Boolean = tabCount > 1 && width / tabCount >= TabColumnMinWidth

// A page's rows (a checkbox, a label and a value) still read on one line at this width
private val TabColumnMinWidth = 240.dp
