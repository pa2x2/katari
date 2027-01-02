package eu.kanade.tachiyomi.ui.reader.window

import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager

/** The frame on a button the pages offer, such as Retry on one that failed to load ([Modifier.pagesFocus]). */
@Stable
internal class PagesFocus(private val focusManager: FocusManager) {
    var hasFocus = false
        internal set

    /** Moves the frame to the page's next button in [direction]; false past the last of them. */
    fun move(direction: FocusDirection): Boolean = focusManager.moveFocus(direction)
}

@Composable
internal fun rememberPagesFocus(): PagesFocus {
    val focusManager = LocalFocusManager.current
    return remember(focusManager) { PagesFocus(focusManager) }
}

/** Follows the frame in the pages, which the arrows keep in them. */
internal fun Modifier.pagesFocus(focus: PagesFocus): Modifier = this
    .onFocusChanged { focus.hasFocus = it.hasFocus }
    .focusProperties { onExit = { if (requestedFocusDirection in Arrows) cancelFocusChange() } }
    .focusGroup()

private val Arrows = setOf(FocusDirection.Left, FocusDirection.Right, FocusDirection.Up, FocusDirection.Down)
