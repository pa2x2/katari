package app.katari.entry.viewer.chrome.ui.bars

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.navigation.ViewerPanel
import app.katari.presentation.kit.navigation.ViewerPanelBackdrop
import app.katari.presentation.kit.navigation.ViewerPanelEdge
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.theme.ContentTone
import app.katari.presentation.kit.theme.KatariTheme

/**
 * A reader's bottom panel: [position], its slider, over a row of its tools, which share the row's width up to a
 * button's width each and gather in its middle in a wider window. [attached] floats above the panel, such as a return
 * pill.
 */
@Composable
fun ReaderChromeBottomBar(
    modifier: Modifier = Modifier,
    attached: @Composable ColumnScope.() -> Unit = {},
    position: (@Composable () -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    ViewerPanel(
        edge = ViewerPanelEdge.Bottom,
        backdrop = ViewerPanelBackdrop.Pages,
        modifier = modifier,
        attached = attached,
    ) {
        position?.invoke()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = KatariTheme.spacing.s),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/**
 * A tool of a [ReaderChromeBottomBar], touchable across its share of the row, as far as a button's width. [shortcut] is
 * the key that does the same, which the button's tooltip names.
 */
@Composable
fun RowScope.ReaderChromeBottomBarAction(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: ContentTone = ContentTone.Inherit,
    shortcut: KeyboardShortcut? = null,
) {
    // The share goes on a box around the button: in a window worked with a mouse the button sits inside its tooltip's
    // box, which a weight given to the button would not reach
    Box(
        modifier = Modifier
            .weight(1f, fill = false)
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
        )
    }
}

// More than a phone's row of six tools gives each, so such a row spreads across a phone as before; a row of fewer
// tools, or a wider window, gathers them in the middle
private const val TOOL_WIDTH_IN_TOUCH_TARGETS = 2
