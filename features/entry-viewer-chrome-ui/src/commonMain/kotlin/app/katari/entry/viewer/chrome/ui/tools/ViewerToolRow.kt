package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A reader's row of tools under its slider, which share the row's width up to a button's width each and gather in its
 * middle in a wider window. The row holds a tool per touch target, or fewer, wider ones with names; the tools past
 * that show in the top bar's menu instead. While arranging, it shows them all, those past its room dimmed.
 */
@Composable
internal fun <T : Enum<T>> ViewerToolRow(
    state: ViewerToolsState<T>,
    items: List<ViewerToolItem<T>>,
    modifier: Modifier = Modifier,
) {
    val row = state.rowTools(items)
    val shownTools = row.shown.map { it.tool }
    val named = state.layout.showsNames
    val touchTarget = KatariTheme.sizes.touchTarget
    val slotWidth = if (named) touchTarget * NAMED_SLOT_IN_TOUCH_TARGETS else touchTarget
    Layout(
        content = {
            row.shown.forEach { item ->
                key(item.tool) {
                    // The share goes on the box around the button: in a window worked with a mouse the button sits
                    // inside its tooltip's box, which a share given to the button would not reach
                    ViewerToolButton(
                        state = state,
                        item = item,
                        place = ViewerToolPlace.BottomRow,
                        shown = shownTools,
                        named = named,
                        modifier = Modifier.widthIn(max = touchTarget * TOOL_WIDTH_IN_TOUCH_TARGETS),
                        buttonModifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = touchTarget + KatariTheme.spacing.s),
                        dimmed = item.tool in row.dimmed,
                    )
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = KatariTheme.spacing.s),
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        state.rowSlots = width / slotWidth.roundToPx()
        val share = if (measurables.isEmpty()) 0 else width / measurables.size
        val placeables = measurables.map {
            it.measure(constraints.copy(minWidth = 0, maxWidth = share, minHeight = 0))
        }
        val height = placeables.maxOfOrNull { it.height } ?: 0
        layout(width, height) {
            var x = (width - placeables.sumOf { it.width }) / 2
            placeables.forEach {
                it.placeRelative(x, (height - it.height) / 2)
                x += it.width
            }
        }
    }
}

// More than a phone's row of six tools gives each, so such a row spreads across a phone as before; a row of fewer
// tools, or a wider window, gathers them in the middle
private const val TOOL_WIDTH_IN_TOUCH_TARGETS = 2

// A name under the icon needs more room than the icon alone, so a named row holds fewer tools
private const val NAMED_SLOT_IN_TOUCH_TARGETS = 1.5f
