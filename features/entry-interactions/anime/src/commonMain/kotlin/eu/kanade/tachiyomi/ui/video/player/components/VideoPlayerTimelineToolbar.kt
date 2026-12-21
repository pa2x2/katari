package eu.kanade.tachiyomi.ui.video.player.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import app.katari.entry.interactions.player.tools.PlayerTool
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolSlot
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.navigation.MediaToolbar
import app.katari.presentation.kit.navigation.MediaToolbarButton
import app.katari.presentation.kit.navigation.mediaToolbarSlot

/**
 * The bottom panel's row under the timeline: the player's [tools] placed in it, in their order, and the chapter playing
 * after them. Under a mouse a [transport] and [volume] lead the row, as on a desktop player's bar, the chapter after
 * them, and the tools sit at its end. The tools with a label, such as the speed playing, show it by their icon, and
 * every tool its name where names show, while the row has room: labels drop from the last tool first. The row holds as
 * many tools as fit without their labels beside the transport, and the last ones past that show in the top bar's menu
 * instead. While arranging, the row keeps every tool placed in it, sharing its room, and the volume gives way to them.
 */
@Composable
internal fun VideoPlayerTimelineToolbar(
    /** The episode and playback buttons leading the row under a mouse, given the slot each takes; null by touch. */
    transport: (@Composable (slot: Modifier) -> Unit)?,
    /** The volume button and slider, where the controls set the volume. */
    volume: (@Composable () -> Unit)?,
    /** The chapter playing, given the slot it takes; null without chapters. */
    chapter: (@Composable (Modifier) -> Unit)?,
    tools: ViewerToolsState<PlayerTool>,
    toolItems: List<ViewerToolItem<PlayerTool>>,
    modifier: Modifier = Modifier,
) {
    // Under a mouse the tools sit at the end, leaving the start to the transport
    val toolsTrailing = transport != null
    val row = tools.rowTools(toolItems)
    val shownTools = row.shown.map { it.tool }
    val named = tools.layout.showsNames
    MediaToolbar(
        modifier = modifier,
        onButtonRoom = { tools.rowSlots = it },
        keepsEveryButton = tools.arranging,
    ) {
        // However narrow the window, the bar keeps its episode and playback buttons; the volume makes way for tools
        transport?.invoke(Modifier.mediaToolbarSlot(alwaysShown = true))
        if (!tools.arranging) volume?.invoke()
        row.shown.forEachIndexed { index, item ->
            key(item.tool) {
                val label = item.label ?: item.name.takeIf { named }
                ViewerToolSlot(
                    state = tools,
                    item = item,
                    place = ViewerToolPlace.BottomRow,
                    shown = shownTools,
                    modifier = Modifier.mediaToolbarSlot(
                        trailing = toolsTrailing,
                        labelDropOrder = (row.shown.size - 1 - index).takeIf { label != null },
                    ),
                ) { press ->
                    val enabled = item.tool !in row.dimmed
                    if (label != null) {
                        MediaToolbarButton(
                            icon = item.icon,
                            label = label,
                            onClick = press.onClick,
                            iconDescription = item.name,
                            modifier = press.modifier,
                            enabled = enabled,
                            onLongClick = press.onLongClick,
                        )
                    } else {
                        IconButton(
                            icon = item.icon,
                            contentDescription = item.name,
                            onClick = press.onClick,
                            modifier = press.modifier,
                            size = IconButtonSize.Large,
                            tone = item.tone,
                            enabled = enabled,
                            shortcut = item.shortcut,
                            onLongClick = press.onLongClick,
                            onLongClickLabel = press.longClickLabel,
                        )
                    }
                }
            }
        }
        chapter?.invoke(Modifier.mediaToolbarSlot(fillsLeftover = true))
    }
}
