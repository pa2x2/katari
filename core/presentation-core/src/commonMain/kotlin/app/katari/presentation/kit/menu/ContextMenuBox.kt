package app.katari.presentation.kit.menu

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import app.katari.presentation.kit.pointer.LocalWindowHasMouse

/**
 * [content], such as a row, whose menu also opens on a right-click anywhere on it, at the pointer, in a window worked
 * with a mouse, and from the keyboard on the menu key with focus in it: the items of the row's ⋮ menu, such as a title's moves in a merge's order. [menu] receives a callback
 * that closes it; without [enabled], such as while the row's menu would be empty, a right-click opens nothing.
 */
@Composable
fun ContextMenuBox(
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    var openAt by remember { mutableStateOf<Offset?>(null) }
    val opens = enabled && LocalWindowHasMouse.current
    var size by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier = modifier
            .onSizeChanged { size = it }
            .menuKey(enabled) { openAt = size.center.toOffset() }
            .pointerInput(opens) {
                if (!opens) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type != PointerEventType.Press || !event.buttons.isSecondaryPressed) continue
                        val change = event.changes.firstOrNull { it.pressed && !it.previousPressed && !it.isConsumed }
                            ?: continue
                        change.consume()
                        openAt = change.position
                    }
                }
            },
    ) {
        content()
        openAt?.let { position ->
            ContextMenu(position = position, onDismissRequest = { openAt = null }) {
                menu { openAt = null }
            }
        }
    }
}
