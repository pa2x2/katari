package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.theme.ContentTone

/**
 * One of a viewer's tools as it is now: what it shows, what it does and what a menu says of its state. A tool that
 * doesn't apply right now, such as Auto-scroll in a paged mode or Shift pages with one page showing, is not [available]:
 * the viewer leaves it out, while arranging still shows it so it can be put somewhere. [label] is text a row of
 * labelled buttons, such as the player's, keeps by the icon whether or not names show, such as the speed playing.
 */
@Immutable
class ViewerToolItem<T : Any>(
    val tool: T,
    val icon: ImageVector,
    val name: String,
    val onClick: () -> Unit,
    val state: ViewerToolState = ViewerToolState.Action,
    val tone: ContentTone = ContentTone.Inherit,
    val shortcut: KeyboardShortcut? = null,
    val twinkle: Boolean = false,
    val label: String? = null,
    val available: Boolean = true,
)

/** What a tool's menu item shows of it. */
sealed interface ViewerToolState {
    data object Action : ViewerToolState

    /** On or off, such as Crop borders: a check in the menu. */
    data class Switch(val on: Boolean) : ViewerToolState

    /** One of several, such as the reading mode: the menu names the current one. */
    data class Choice(val current: String) : ViewerToolState
}
