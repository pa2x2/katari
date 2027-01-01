package app.katari.presentation.kit.list

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.semantics
import app.katari.presentation.kit.feedback.KeysTip
import app.katari.presentation.kit.focus.FocusPlaceKind
import app.katari.presentation.kit.focus.LocalRowFocus
import app.katari.presentation.kit.focus.focusFramesShown
import app.katari.presentation.kit.focus.focusPlace
import app.katari.presentation.kit.shortcut.KeyPress
import app.katari.presentation.kit.shortcut.KeyboardShortcut
import app.katari.presentation.kit.shortcut.KeyboardShortcutHandler
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.shortcut.ShortcutGroup
import app.katari.presentation.kit.shortcut.ShortcutKeys
import app.katari.presentation.kit.shortcut.toKeyPress
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * Lets the keyboard move the row in [content], the list's item [key], from [position]: while the row or a button in it
 * is focused, Alt with ↑ or ↓ moves it one place and Alt with Home or End to the top or bottom. Focus and the list's
 * scroll go along with it. A tip over the framed row names the keys, and the list of shortcuts has them too. A null
 * [position] moves nothing.
 */
@Composable
internal fun ReorderKeys(key: Any, position: ReorderPosition?, content: @Composable () -> Unit) {
    val list = LocalRowListState.current
    val scope = rememberCoroutineScope()
    val mover = remember(list, scope) { RowMover(list, scope) }
    if (position != null && LocalKeyboardShortcuts.current != null) ReorderShortcuts()
    KeysTip(
        text = stringResource(MR.strings.action_move_in_list),
        keys = position?.stepKeys().orEmpty(),
        shown = position != null && LocalRowFocus.current?.focused == true && focusFramesShown(),
    ) {
        Box(
            modifier = Modifier
                .bringIntoViewRequester(mover.row)
                .onKeyEvent { event ->
                    val target = position?.target(event.toKeyPress()) ?: return@onKeyEvent false
                    if (event.type == KeyEventType.KeyDown) mover.move(key, position, target)
                    true
                },
            propagateMinConstraints = true,
        ) {
            CompositionLocalProvider(LocalReorderPosition provides position, content = content)
        }
    }
}

/** Lets the keyboard stop at a row that does nothing when pressed, where it is one to move ([ReorderKeys]). */
@Composable
internal fun Modifier.focusableToReorder(): Modifier {
    if (LocalReorderPosition.current == null) return this
    val interactions = remember { MutableInteractionSource() }
    return focusPlace(FocusPlaceKind.Control)
        .semantics(mergeDescendants = true) {}
        .indication(interactions, LocalIndication.current)
        .focusable(interactionSource = interactions)
}

/** Where the row around stands in its reorderable list; null for a row with nowhere to move. */
internal val LocalReorderPosition = compositionLocalOf<ReorderPosition?> { null }

/** The scroll of the [app.katari.presentation.kit.layout.RowList] around a row. */
internal val LocalRowListState = staticCompositionLocalOf<LazyListState?> { null }

private class RowMover(private val list: LazyListState?, private val scope: CoroutineScope) {
    val row = BringIntoViewRequester()
    private var moving = false

    fun move(key: Any, position: ReorderPosition, target: Int) {
        // A held key repeats before the row has its new position, and would move whatever took its old one
        if (moving || target == position.index) return
        moving = true
        val index = list?.layoutInfo?.visibleItemsInfo?.firstOrNull { it.key == key }?.index
        // The list otherwise keeps its topmost row in place, and one moved down from there would take the scroll along
        list?.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        position.onMove(target)
        scope.launch {
            repeat(FRAMES_TO_MOVE) { withFrameNanos {} }
            moving = false
            val moved = index?.plus(target - position.index)
            if (list != null && moved != null && list.layoutInfo.visibleItemsInfo.none { it.index == moved }) {
                list.scrollToItem(moved)
            }
            row.bringIntoView()
        }
    }
}

/** The place a key moves the row to, which is its own at an end of the list; null for any other key. */
private fun ReorderPosition.target(press: KeyPress): Int? {
    if (press != KeyPress(press.key, alt = true)) return null
    val target = when (press.key) {
        Key.DirectionUp -> index - 1
        Key.DirectionDown -> index + 1
        Key.MoveHome -> 0
        Key.MoveEnd -> count - 1
        else -> return null
    }
    return target.coerceIn(0, count - 1)
}

@Composable
private fun ReorderPosition.stepKeys(): List<ShortcutKeys> = listOfNotNull(
    ShortcutKeys.Chord.of(Key.DirectionUp, alt = true).takeIf { index > 0 },
    ShortcutKeys.Chord.of(Key.DirectionDown, alt = true).takeIf { index < count - 1 },
)

/** For the list of shortcuts only: the focused row takes the keys itself. */
@Composable
private fun ReorderShortcuts() {
    KeyboardShortcutHandler(
        KeyboardShortcut(
            id = "reorder.step",
            label = stringResource(MR.strings.keyboard_shortcut_reorder),
            keys = listOf(
                ShortcutKeys.Chord.of(Key.DirectionUp, alt = true),
                ShortcutKeys.Chord.of(Key.DirectionDown, alt = true),
            ),
            group = ShortcutGroup.CurrentScreen,
        ),
    ) {}
    KeyboardShortcutHandler(
        KeyboardShortcut(
            id = "reorder.end",
            label = stringResource(MR.strings.keyboard_shortcut_reorder_end),
            keys = listOf(
                ShortcutKeys.Chord.of(Key.MoveHome, alt = true),
                ShortcutKeys.Chord.of(Key.MoveEnd, alt = true),
            ),
            group = ShortcutGroup.CurrentScreen,
        ),
    ) {}
}

// The new order may come back through a view model, and is laid out a frame later
private const val FRAMES_TO_MOVE = 2
