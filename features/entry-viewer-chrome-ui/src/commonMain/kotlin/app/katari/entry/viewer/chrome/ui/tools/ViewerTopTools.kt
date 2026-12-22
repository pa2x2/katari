package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.Edit
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.menu.CheckMenuItem
import app.katari.presentation.kit.menu.DropdownMenuDivider
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.menu.OverflowMenu
import app.katari.presentation.kit.theme.KatariTheme
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * A viewer's tools for its top bar's actions, at [size] beside the bar's other buttons: the ones placed there, then
 * More, listing the bottom row's tools it has no room for, the menu's tools and Arrange tools, which More gives way to
 * while arranging. The bar marks itself with [viewerToolPlace] so a drop anywhere on it lands among these.
 */
@Composable
fun <T : Enum<T>> ViewerTopTools(
    state: ViewerToolsState<T>,
    items: List<ViewerToolItem<T>>,
    size: IconButtonSize = IconButtonSize.Standard,
) {
    val byTool = items.associateBy { it.tool }
    val shown = state.shown(ViewerToolPlace.TopBar, byTool)
    val shownTools = shown.map { it.tool }
    Row(verticalAlignment = Alignment.CenterVertically) {
        shown.forEach { item ->
            key(item.tool) {
                ViewerToolButton(state, item, ViewerToolPlace.TopBar, shownTools, named = false, size = size)
            }
        }
    }
    if (!state.arranging) {
        OverflowMenu(modifier = Modifier.mediaControl(), size = size) { close ->
            val menuItems = state.menuItems(byTool)
            menuItems.forEach { item -> ViewerToolMenuItem(item, close) }
            if (menuItems.isNotEmpty()) DropdownMenuDivider()
            DropdownMenuItem(
                label = stringResource(MR.strings.viewer_tools_arrange),
                icon = MaterialSymbols.Rounded.Edit,
                onClick = {
                    close()
                    state.startArranging()
                },
                modifier = Modifier.mediaControl(),
            )
        }
    }
}

/**
 * The top bar's tools held still, as a player's are while its controls are locked: every one, More included, leaves an
 * empty slot of its [size] but [kept], which [content] draws in its place, so it stays exactly where it was. A [kept]
 * tool placed off the top bar takes More's slot, the bar's end.
 */
@Composable
fun <T : Enum<T>> ViewerTopToolsHeld(
    state: ViewerToolsState<T>,
    items: List<ViewerToolItem<T>>,
    kept: T,
    size: IconButtonSize,
    content: @Composable () -> Unit,
) {
    val shown = state.shown(ViewerToolPlace.TopBar, items.associateBy { it.tool }).map { it.tool }
    val slot = Modifier.size(
        when (size) {
            IconButtonSize.Standard -> KatariTheme.sizes.touchTarget
            IconButtonSize.Large -> KatariTheme.sizes.touchTargetLarge
        },
    )
    Row(verticalAlignment = Alignment.CenterVertically) {
        shown.forEach { tool ->
            if (tool == kept) content() else Box(modifier = slot)
        }
        if (kept in shown) Box(modifier = slot) else content()
    }
}

/**
 * A tool in the top bar's menu, saying what it is set to: checked when on, or naming the current choice. Like every
 * item of the menu it is a media control, so a mouse resting on the open menu keeps a player's controls, and with them
 * the menu, shown.
 */
@Composable
private fun <T : Any> ViewerToolMenuItem(item: ViewerToolItem<T>, close: () -> Unit) {
    when (val toolState = item.state) {
        is ViewerToolState.Switch -> CheckMenuItem(
            label = item.name,
            checked = toolState.on,
            onCheckedChange = { item.onClick() },
            icon = item.icon,
            modifier = Modifier.mediaControl(),
        )
        is ViewerToolState.Choice -> DropdownMenuItem(
            label = item.name,
            onClick = {
                close()
                item.onClick()
            },
            icon = item.icon,
            supportingLabel = toolState.current,
            modifier = Modifier.mediaControl(),
        )
        ViewerToolState.Action -> DropdownMenuItem(
            label = item.name,
            onClick = {
                close()
                item.onClick()
            },
            icon = item.icon,
            modifier = Modifier.mediaControl(),
        )
    }
}
