package app.katari.entry.viewer.chrome.ui.tools

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutDirection
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import app.katari.entry.viewer.chrome.ui.pointer.mediaControl
import app.katari.entry.viewer.settings.tools.ViewerToolPlace
import app.katari.presentation.kit.button.IconButton
import app.katari.presentation.kit.button.IconButtonSize
import app.katari.presentation.kit.button.StackedActionButton
import app.katari.presentation.kit.control.DropEdge
import app.katari.presentation.kit.control.dragSource
import app.katari.presentation.kit.control.dropInsertionIndicator
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * One tool in a bar, under its name where [named], at [size] beside the bar's other buttons. A [dimmed] one is a tool
 * the row has no room for, which the menu shows instead.
 */
@Composable
internal fun <T : Enum<T>> ViewerToolButton(
    state: ViewerToolsState<T>,
    item: ViewerToolItem<T>,
    place: ViewerToolPlace,
    shown: List<T>,
    named: Boolean,
    modifier: Modifier = Modifier,
    buttonModifier: Modifier = Modifier,
    size: IconButtonSize = IconButtonSize.Standard,
    dimmed: Boolean = false,
) {
    ViewerToolSlot(state, item, place, shown, modifier) { press ->
        if (named) {
            StackedActionButton(
                label = item.name,
                icon = item.icon,
                onClick = press.onClick,
                modifier = buttonModifier.then(press.modifier),
                tone = item.tone,
                dense = true,
                onLongClick = press.onLongClick,
                enabled = !dimmed,
                twinkle = item.twinkle,
            )
        } else {
            IconButton(
                icon = item.icon,
                contentDescription = item.name,
                onClick = press.onClick,
                modifier = buttonModifier.then(press.modifier),
                size = size,
                tone = item.tone,
                enabled = !dimmed,
                shortcut = item.shortcut,
                twinkle = item.twinkle,
                onLongClick = press.onLongClick,
                onLongClickLabel = press.longClickLabel,
            )
        }
    }
}

/**
 * Holds one of a viewer's tools, shown among [shown] in [place], for [button] to draw with what a press does: holding it
 * down or right-clicking it opens arranging, and while arranging a press does nothing and the slot is what a drag picks
 * up. A viewer that draws its own buttons, such as the player's labelled ones, puts each of its tools in one.
 */
@Composable
fun <T : Enum<T>> ViewerToolSlot(
    state: ViewerToolsState<T>,
    item: ViewerToolItem<T>,
    place: ViewerToolPlace,
    shown: List<T>,
    modifier: Modifier = Modifier,
    button: @Composable (ViewerToolPress) -> Unit,
) {
    val arranging = state.arranging
    val stateDescription = item.state.description()
    val press = ViewerToolPress(
        onClick = if (arranging) ({}) else item.onClick,
        onLongClick = if (arranging) null else state::startArranging,
        longClickLabel = stringResource(MR.strings.viewer_tools_arrange),
        modifier = Modifier
            .mediaControl()
            .then(
                if (stateDescription != null) {
                    Modifier.semantics { this.stateDescription = stateDescription }
                } else {
                    Modifier
                },
            ),
    )
    Box(
        modifier = modifier.then(
            if (arranging) Modifier.viewerToolDragSource(state, item, place, shown) else Modifier,
        ),
        contentAlignment = Alignment.Center,
    ) {
        button(press)
    }
}

/** What pressing a tool's button does, for a [ViewerToolSlot]'s button to take. */
class ViewerToolPress(
    /** The tool's action; nothing while arranging. */
    val onClick: () -> Unit,
    /** Opens arranging; null while arranging. */
    val onLongClick: (() -> Unit)?,
    /** What accessibility services call [onLongClick]. */
    val longClickLabel: String,
    /** For the button itself: reads out the tool's state and keeps a media viewer's controls up under a mouse. */
    val modifier: Modifier,
)

/** What accessibility services read of a tool's state, which its icon or colour shows. */
@Composable
internal fun ViewerToolState.description(): String? = when (this) {
    ViewerToolState.Action -> null
    is ViewerToolState.Switch -> stringResource(if (on) MR.strings.on else MR.strings.off)
    is ViewerToolState.Choice -> current
}

/**
 * Makes [item]'s tool, shown among [shown] in [place], what an arranging drag picks up, marking where the dragged tool would
 * land beside it. Positions are kept in the window's coordinates, which the places' bounds share.
 */
internal fun <T : Enum<T>> Modifier.viewerToolDragSource(
    state: ViewerToolsState<T>,
    item: ViewerToolItem<T>,
    place: ViewerToolPlace,
    shown: List<T>,
): Modifier {
    val tool = item.tool
    val edge = state.dropEdge(place, tool, shown)
    fun inWindow(local: Offset) = (state.toolBounds[tool]?.topLeft ?: Offset.Zero) + local
    return onGloballyPositioned { state.toolBounds[tool] = it.boundsInRoot() }
        .dragSource(
            onDragStart = { state.startDrag(item, inWindow(it)) },
            onDrag = { state.drag(inWindow(it)) },
            onDragEnd = state::drop,
            onDragCancel = state::endDrag,
        )
        .dropInsertionIndicator(visible = edge != null, edge = edge ?: DropEdge.Start, valid = !state.dropRefused)
}

/**
 * Makes this the room an arranging drag drops [place]'s tools in, such as a viewer's whole top panel, so a drop
 * anywhere on the bar counts and not only on its tools.
 */
fun Modifier.viewerToolPlace(state: ViewerToolsState<*>, place: ViewerToolPlace): Modifier =
    if (state.arranging) this then ViewerToolPlaceElement(state, place) else this

/** A node for the direction the place itself is laid out in, which a player's bar has of its own. */
private data class ViewerToolPlaceElement(
    val state: ViewerToolsState<*>,
    val place: ViewerToolPlace,
) : ModifierNodeElement<ViewerToolPlaceNode>() {
    override fun create() = ViewerToolPlaceNode(state, place)

    override fun update(node: ViewerToolPlaceNode) {
        node.state = state
        node.place = place
    }
}

private class ViewerToolPlaceNode(
    var state: ViewerToolsState<*>,
    var place: ViewerToolPlace,
) : Modifier.Node(), GlobalPositionAwareModifierNode {
    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        state.placeBounds[place] = ViewerToolPlaceBounds(coordinates.boundsInRoot(), requireLayoutDirection())
    }
}
