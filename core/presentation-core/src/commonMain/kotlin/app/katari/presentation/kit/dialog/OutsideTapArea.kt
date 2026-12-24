package app.katari.presentation.kit.dialog

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * The window of a dialog or sheet that places its own panel, behind that panel: a tap on it lands outside the panel and
 * calls [onTap] while [enabled]. The panel's surface takes the taps that land on it, so they never reach this area.
 *
 * It sits behind the panel rather than around it. Around it, the panel would need a clickable of its own to keep its
 * taps, and a clickable merges what it holds into one node, so assistive tools would read the panel's whole content as
 * a single item.
 *
 * It answers a pointer only. The keyboard and a screen reader close the window with Escape and Back, and would
 * otherwise stop on an area with no name.
 */
@Composable
internal fun BoxScope.OutsideTapArea(enabled: Boolean, onTap: () -> Unit) {
    Box(
        modifier = Modifier
            .matchParentSize()
            .onOutsideTap(onTap.takeIf { enabled }),
    )
}

/** Runs [onTap] for a tap on an area beside a panel, which only a pointer finds, as on [OutsideTapArea]. */
@Composable
internal fun Modifier.onOutsideTap(onTap: (() -> Unit)?): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    return pointerInput(Unit) { detectTapGestures { currentOnTap?.invoke() } }
}
