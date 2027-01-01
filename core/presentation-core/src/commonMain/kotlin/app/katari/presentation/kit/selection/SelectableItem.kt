package app.katari.presentation.kit.selection

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import app.katari.presentation.kit.focus.ClearOfBars
import app.katari.presentation.kit.menu.menuKey
import kotlinx.coroutines.launch

/**
 * Makes this item of the enclosing [SelectableItems] answer the mouse. Ctrl+click runs [onToggle], which adds the item
 * to the screen's selection or takes it out, and Shift+click [onSelectRange], which selects the range from the item
 * selected last to this one as a long press does, or [onToggle] where the item has no range. An item that can't be
 * selected leaves both null. [onOpen] is what the item's click does outside a selection, offered as the menu's Open,
 * and [actions] are the item's own, such as removing a history entry.
 *
 * Pass it in the modifier of the item's row, tile or card: it takes the mouse presses it acts on before the item's own
 * click sees them.
 */
@Composable
fun Modifier.selectableItem(
    selected: Boolean,
    onToggle: (() -> Unit)?,
    onSelectRange: (() -> Unit)?,
    onOpen: (() -> Unit)?,
    actions: List<ItemAction> = emptyList(),
): Modifier {
    val inView = if (selected && LocalKeepsSelectedInView.current) Modifier.keptInView() else Modifier
    val items = LocalSelectableItems.current ?: return then(inView)
    val pointer by rememberUpdatedState(ItemPointer(selected, onToggle, onSelectRange, onOpen, actions))
    val placement = remember { ItemPlacement() }
    return then(inView)
        .onPlaced { placement.coordinates = it }
        .menuKey {
            placement.coordinates?.let { items.openMenu(pointer, it, it.size.center.toOffset()) }
        }
        .pointerInput(items) {
            awaitPointerEventScope {
                while (true) {
                    // Seen before the item's click, which must not also act on these presses
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.type != PointerEventType.Press) continue
                    val change = event.changes.firstOrNull { it.pressed && !it.previousPressed } ?: continue
                    val item = pointer
                    val modifiers = event.keyboardModifiers
                    val action: (() -> Unit)? = when {
                        event.buttons.isSecondaryPressed -> {
                            val coordinates = placement.coordinates
                            // A control in the item that has a menu of its own, such as a download button, opens it
                            if (coordinates != null && !items.claimed(coordinates.localToWindow(change.position))) {
                                { items.openMenu(item, coordinates, change.position) }
                            } else {
                                null
                            }
                        }
                        !event.buttons.isPrimaryPressed -> null
                        modifiers.isCtrlPressed -> item.onToggle
                        modifiers.isShiftPressed -> item.onSelectRange ?: item.onToggle
                        else -> null
                    }
                    if (action != null) {
                        change.consume()
                        action()
                    }
                }
            }
        }
}

/** Scrolls this into view, and again whenever the bars over its list change, such as one growing over it. */
@Composable
private fun Modifier.keptInView(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val bars = LocalBringIntoViewSpec.current as? ClearOfBars
    LaunchedEffect(requester, bars) {
        snapshotFlow { bars?.bottom }.collect {
            // Not awaited: a request joins the scroll under way, where waiting for it would fall behind the bar
            launch { requester.bringIntoView() }
        }
    }
    return bringIntoViewRequester(requester)
}

private class ItemPlacement {
    var coordinates: LayoutCoordinates? = null
}
