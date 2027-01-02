package eu.kanade.tachiyomi.ui.reader.window

import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import eu.kanade.tachiyomi.ui.reader.screen.MangaReaderController
import eu.kanade.tachiyomi.ui.reader.viewer.current
import eu.kanade.tachiyomi.ui.reader.viewer.key.ReaderKeyCommand
import eu.kanade.tachiyomi.ui.reader.viewer.key.readerKeyCommand

/**
 * The reader's keys in a window without keyboard shortcuts: a phone's volume keys, a keyboard's and a TV remote's. They
 * come ahead of what is focused, so the arrows turn pages instead of moving focus, and run as the key comes back up, as
 * the system's own buttons do.
 */
internal class MangaReaderWindowKeys(
    private val controller: MangaReaderController,
    private val pages: PagesFocus,
    private val byRemote: Boolean,
) {
    /** Whether the arrow held now moved the frame as it went down, so its release turns no page. */
    private var arrowMovedFrame = false

    fun onKey(event: KeyEvent): Boolean =
        onVolumeKey(event) ||
            onArrowOnPageButton(event) ||
            controller.bars?.takeOk(event) == true ||
            onReaderKey(event)

    /** The volume keys change the speed of auto scroll while it runs, and otherwise turn pages where the setting says so. */
    private fun onVolumeKey(event: KeyEvent): Boolean {
        val down = when (event.key) {
            Key.VolumeDown -> true
            Key.VolumeUp -> false
            else -> return false
        }
        val viewer = controller.viewer.value ?: return false
        val settings = controller.viewModel.settingsBindings.value ?: return false
        val run: () -> Unit = when {
            controller.isAutoScrollRunning && controller.supportsAutoScroll() -> {
                { controller.changeAutoScrollSpeed(if (down) 1 else -1) }
            }
            settings.volumeKeys.current && !controller.viewModel.state.value.menuVisible -> {
                val forward = down != settings.volumeKeysInverted.current
                { viewer.onPageKey(if (forward) ReaderKeyCommand.NextPage else ReaderKeyCommand.PreviousPage) }
            }
            else -> return false
        }
        if (event.type == KeyEventType.KeyUp) run()
        return true
    }

    // A remote's arrows go between the buttons a page offers, such as Retry, and past the last of them turn the page
    private fun onArrowOnPageButton(event: KeyEvent): Boolean {
        val direction = ArrowDirections[event.key]
        if (!byRemote || direction == null) return false
        if (event.type == KeyEventType.KeyDown) {
            controller.bars?.passing = pages.hasFocus
            arrowMovedFrame = pages.hasFocus && pages.move(direction)
        }
        return arrowMovedFrame
    }

    private fun onReaderKey(event: KeyEvent): Boolean {
        if (controller.viewer.value == null || controller.bars?.arrowsLeaveContent == true) return false
        val command = readerKeyCommand(event) ?: return false
        if (event.type == KeyEventType.KeyUp) controller.onKeyCommand(command)
        return true
    }
}

private val ArrowDirections = mapOf(
    Key.DirectionLeft to FocusDirection.Left,
    Key.DirectionUp to FocusDirection.Up,
    Key.DirectionRight to FocusDirection.Right,
    Key.DirectionDown to FocusDirection.Down,
)
