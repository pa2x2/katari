package app.katari.presentation.kit.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * Content that fills the whole window rather than sitting beside the floating docks, such as an immersive feed, a
 * story or a viewer: while it is shown, every [FloatingDockHost] around the screen it is in hides its dock, and neither
 * it nor a sheet or dialog opened from it keeps room for one. Build any view that draws edge to edge in it, so the
 * docks step aside by themselves instead of each such view having to ask.
 */
@Composable
fun FullWindowContent(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    HideDocks(hidden = true)
    CompositionLocalProvider(
        LocalDockClearance provides DockClearance.None,
        LocalDockOnScreen provides DockClearance.None,
    ) {
        Box(modifier = modifier, content = content)
    }
}

/**
 * Hides the docks around the screen this is composed in while [hidden] holds, for a screen that takes the window for a
 * while, such as setup, which offers no way out of it. Content that fills the window goes in [FullWindowContent]
 * instead, and a selection uses [HideDocksForSelection].
 */
@Composable
fun HideDocks(hidden: Boolean) {
    val requests = LocalDockHideRequests.current ?: return
    DisposableEffect(requests, hidden) {
        if (hidden) requests.add()
        onDispose { if (hidden) requests.remove() }
    }
}

/**
 * Makes way for a selection on the screen this is composed in while [selecting] holds, such as the library's, whose
 * action bar takes a floating dock's place: floating docks hide, while a [Sidebar] stays, so the content doesn't move
 * sideways, and picking a page from it calls [onEndSelection] first, as leaving the screen ends its selection.
 */
@Composable
fun HideDocksForSelection(selecting: Boolean, onEndSelection: () -> Unit) {
    val requests = LocalDockHideRequests.current ?: return
    val currentOnEndSelection by rememberUpdatedState(onEndSelection)
    DisposableEffect(requests, selecting) {
        val selection = DockSelection { currentOnEndSelection() }
        if (selecting) requests.addSelection(selection)
        onDispose { if (selecting) requests.removeSelection(selection) }
    }
}

/** A selection made way for by [HideDocksForSelection], which [end] ends. */
internal class DockSelection(val end: () -> Unit)

/**
 * The requests to hide the docks made from the content of one [FloatingDockHost] or one [DockedScreen]. A host's
 * requests also count towards the screen or host it is nested in, so a home tab's request hides the side dock beside
 * home as well as the tabs' own bottom dock.
 */
@Stable
internal class DockHideRequests(private val outer: DockHideRequests?) {
    private var count by mutableIntStateOf(0)
    private val selections = mutableStateListOf<DockSelection>()

    /** Whether a dock at [placement] hides: every dock for the window taken, a floating one for a selection too. */
    fun hides(placement: DockPlacement): Boolean =
        count > 0 || (placement != DockPlacement.Sidebar && selections.isNotEmpty())

    fun add() {
        count++
        outer?.add()
    }

    fun remove() {
        count--
        outer?.remove()
    }

    fun addSelection(selection: DockSelection) {
        selections += selection
        outer?.addSelection(selection)
    }

    fun removeSelection(selection: DockSelection) {
        selections -= selection
        outer?.removeSelection(selection)
    }

    fun endSelections() {
        selections.toList().forEach { it.end() }
    }
}

internal val LocalDockHideRequests = compositionLocalOf<DockHideRequests?> { null }
