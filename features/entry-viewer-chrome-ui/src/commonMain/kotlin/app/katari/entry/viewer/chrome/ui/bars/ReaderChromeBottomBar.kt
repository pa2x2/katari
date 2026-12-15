package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme

/** What a [ReaderChromeBottomBar]'s tools are laid out in. */
interface ReaderChromeBottomBarScope

private object ToolRow : ReaderChromeBottomBarScope

/**
 * A reader's bottom panel: [position], its slider, over a row of its tools, which share the row's width up to a
 * button's width each and gather in its middle in a wider window. Where the row would give a tool less than a touch
 * target, its optional tools are left out. [attached] floats above the panel, such as a return pill.
 */
@Composable
fun ReaderChromeBottomBar(
    modifier: Modifier = Modifier,
    attached: @Composable ColumnScope.() -> Unit = {},
    position: (@Composable () -> Unit)? = null,
    content: @Composable ReaderChromeBottomBarScope.() -> Unit,
) {
    ViewerPanel(
        edge = ViewerPanelEdge.Bottom,
        backdrop = ViewerPanelBackdrop.Pages,
        modifier = modifier,
        attached = attached,
    ) {
        position?.invoke()
        val touchTarget = KatariTheme.sizes.touchTarget
        Layout(
            content = { ToolRow.content() },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KatariTheme.spacing.s),
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val crowded = measurables.size * touchTarget.roundToPx() > width
            val tools = if (crowded) measurables.filter { it.layoutId != OptionalTool } else measurables
            val share = if (tools.isEmpty()) 0 else width / tools.size
            val placeables = tools.map { it.measure(constraints.copy(minWidth = 0, maxWidth = share, minHeight = 0)) }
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
}

/**
 * A tool of a [ReaderChromeBottomBar], touchable across its share of the row, as far as a button's width. [shortcut] is
 * the key that does the same, which the button's tooltip names. An [optional] tool is one the panel's other ways reach
 * too, such as a settings shortcut, which the row leaves out where it is crowded. [twinkle] glints its icon's stars while
 * the work it stands for runs.
 */
@Composable
fun ReaderChromeBottomBarScope.ReaderChromeBottomBarAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Inherit,
    shortcut: KeyboardShortcut? = null,
    optional: Boolean = false,
    twinkle: Boolean = false,
) {
    // The share goes on a box around the button: in a window worked with a mouse the button sits inside its tooltip's
    // box, which a share given to the button would not reach
    Box(
        modifier = Modifier
            .then(if (optional) Modifier.layoutId(OptionalTool) else Modifier)
            .widthIn(max = KatariTheme.sizes.touchTarget * TOOL_WIDTH_IN_TOUCH_TARGETS),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(
            icon = icon,
            contentDescription = contentDescription,
            onClick = onClick,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = KatariTheme.sizes.touchTarget + KatariTheme.spacing.s),
            tone = tone,
            shortcut = shortcut,
            twinkle = twinkle,
        )
    }
}

private object OptionalTool

// More than a phone's row of six tools gives each, so such a row spreads across a phone as before; a row of fewer
// tools, or a wider window, gathers them in the middle
private const val TOOL_WIDTH_IN_TOUCH_TARGETS = 2
