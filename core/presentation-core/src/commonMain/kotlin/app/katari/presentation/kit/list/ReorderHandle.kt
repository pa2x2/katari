package app.katari.presentation.kit.list

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitTouchSlopOrCancellation
import androidx.compose.foundation.gestures.drag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.DragHandle
import app.katari.icons.materialsymbols.rounded.KeyboardArrowDown
import app.katari.icons.materialsymbols.rounded.KeyboardArrowUp
import app.katari.icons.materialsymbols.rounded.VerticalAlignBottom
import app.katari.icons.materialsymbols.rounded.VerticalAlignTop
import app.katari.presentation.kit.content.Icon
import app.katari.presentation.kit.menu.DropdownMenuItem
import app.katari.presentation.kit.pointer.LocalWindowHasMouse
import app.katari.presentation.kit.pointer.moveCursor
import app.katari.presentation.kit.shortcut.ShortcutKeys
import app.katari.presentation.kit.shortcut.ShortcutKeysCaps
import app.katari.presentation.kit.theme.ContentTone
import sh.calvin.reorderable.DragGestureDetector
import sh.calvin.reorderable.ReorderableCollectionItemScope
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Where a row stands among the [count] rows of a reorderable list it can move between, and how it moves: [onMove]
 * takes the index it moves to. The keyboard, the row's menu ([ReorderMenuItems]) and screen readers move it through it,
 * as dragging does.
 */
@Immutable
class ReorderPosition(
    val index: Int,
    val count: Int,
    val onMove: (toIndex: Int) -> Unit,
)

/**
 * The grip a row in a reorderable list is dragged by, such as a category in Categories or a download in the queue.
 * [modifier] carries the list's drag handling; in a window worked with a mouse the grip shows the move cursor, so it
 * reads as something to drag rather than a plain icon. It takes an icon's room in the row, and a touch reaches it over
 * the standard touch target around it. Use it instead of a drag icon of your own.
 *
 * In a [ReorderableRowGroupItem] given its place in the list, screen readers offer to move the row up, down and to
 * either end. The keyboard moves it from the row itself, so it never stops at the grip.
 */
@Composable
fun ReorderHandle(modifier: Modifier = Modifier, contentDescription: String? = null) {
    val moves = LocalReorderPosition.current?.let { reorderMoves(it) }
    Icon(
        imageVector = MaterialSymbols.Rounded.DragHandle,
        contentDescription = contentDescription,
        modifier = modifier
            .moveCursor()
            .then(
                if (moves == null) {
                    Modifier
                } else {
                    Modifier.semantics {
                        customActions = moves.map { move ->
                            CustomAccessibilityAction(move.label) {
                                move.run()
                                true
                            }
                        }
                    }
                },
            ),
        tone = ContentTone.Secondary,
    )
}

/**
 * Move up, Move down, Move to top and Move to bottom for the row at [position] in the row's ⋮ or right-click menu; the
 * ones that wouldn't move it are left out. A window worked with a mouse and keyboard shows each one's keys beside it.
 */
@Composable
fun ReorderMenuItems(position: ReorderPosition) {
    val showsKeys = LocalWindowHasMouse.current
    reorderMoves(position).forEach { move ->
        DropdownMenuItem(
            label = move.label,
            onClick = move.run,
            icon = move.icon,
            trailing = if (showsKeys) {
                { ShortcutKeysCaps(move.keys) }
            } else {
                null
            },
        )
    }
}

/**
 * In an item of a reorderable list, lets a mouse pick the whole row up from anywhere on it that isn't a button, with
 * the move cursor over it. A touch still drags only by the [ReorderHandle], so the row scrolls the list.
 */
@Composable
fun Modifier.dragsWithMouse(scope: ReorderableCollectionItemScope, enabled: Boolean = true): Modifier {
    if (!enabled) return this
    return with(scope) { moveCursor().draggableHandle(dragGestureDetector = MouseDrag) }
}

private object MouseDrag : DragGestureDetector {
    override suspend fun PointerInputScope.detect(
        onDragStart: (Offset) -> Unit,
        onDragEnd: () -> Unit,
        onDragCancel: () -> Unit,
        onDrag: (change: PointerInputChange, dragAmount: Offset) -> Unit,
    ) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = true)
            if (down.type != PointerType.Mouse) return@awaitEachGesture
            var overSlop = Offset.Zero
            val start = awaitTouchSlopOrCancellation(down.id) { change, over ->
                change.consume()
                overSlop = over
            } ?: return@awaitEachGesture
            onDragStart(start.position)
            onDrag(start, overSlop)
            val ended = drag(start.id) { change ->
                onDrag(change, change.positionChange())
                change.consume()
            }
            if (ended) onDragEnd() else onDragCancel()
        }
    }
}

private class ReorderMove(
    val label: String,
    val icon: ImageVector,
    val keys: ShortcutKeys.Chord,
    val run: () -> Unit,
)

@Composable
private fun reorderMoves(position: ReorderPosition): List<ReorderMove> {
    val last = position.count - 1
    val up = stringResource(MR.strings.action_move_up)
    val down = stringResource(MR.strings.action_move_down)
    val top = stringResource(MR.strings.action_move_to_top)
    val bottom = stringResource(MR.strings.action_move_to_bottom)
    return buildList {
        if (position.index > 0) {
            add(
                ReorderMove(
                    up,
                    MaterialSymbols.Rounded.KeyboardArrowUp,
                    ShortcutKeys.Chord.of(Key.DirectionUp, alt = true),
                ) {
                    position.onMove(position.index - 1)
                },
            )
        }
        if (position.index < last) {
            add(
                ReorderMove(
                    down,
                    MaterialSymbols.Rounded.KeyboardArrowDown,
                    ShortcutKeys.Chord.of(Key.DirectionDown, alt = true),
                ) {
                    position.onMove(position.index + 1)
                },
            )
        }
        if (position.index > 1) {
            add(
                ReorderMove(
                    top,
                    MaterialSymbols.Rounded.VerticalAlignTop,
                    ShortcutKeys.Chord.of(Key.MoveHome, alt = true),
                ) {
                    position.onMove(0)
                },
            )
        }
        if (position.index < last - 1) {
            add(
                ReorderMove(
                    bottom,
                    MaterialSymbols.Rounded.VerticalAlignBottom,
                    ShortcutKeys.Chord.of(Key.MoveEnd, alt = true),
                ) {
                    position.onMove(last)
                },
            )
        }
    }
}
