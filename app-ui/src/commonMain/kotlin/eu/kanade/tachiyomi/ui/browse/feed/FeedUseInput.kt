package eu.kanade.tachiyomi.ui.browse.feed

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState

/**
 * Reports to [use] every press, click, drag and wheel turn in the feeds, seen before the feeds handle it; moving a
 * mouse over them is no use.
 */
internal fun Modifier.reportsFeedUse(use: FeedUse): Modifier = pointerInput(use) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.type == PointerEventType.Scroll || event.changes.any { it.pressed }) use.used()
        }
    }
}

/** Holds [use] while this is shown and the app is in the foreground, as the immersive view, where clips play, is. */
@Composable
internal fun HoldsFeedUse(use: FeedUse) {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val inForeground = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    DisposableEffect(use, inForeground) {
        val release = if (inForeground) use.hold() else null
        onDispose { release?.invoke() }
    }
}
