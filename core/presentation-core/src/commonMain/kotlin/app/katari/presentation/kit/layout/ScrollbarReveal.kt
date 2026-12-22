package app.katari.presentation.kit.layout

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import app.katari.presentation.kit.layout.scroll.ScrollbarFadeDelayMillis
import app.katari.presentation.kit.layout.scroll.ScrollbarFadeDurationMillis
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlin.time.Duration.Companion.milliseconds

/**
 * When a mouse window's scrollbar shows: while its content scrolls, while the pointer moves or scrolls over the content,
 * and while the pointer rests on the bar or drags it. Once that stops it fades as a touch window's scroll indicator
 * does, so a row or list at rest shows only its content. Hidden, the bar still takes clicks, but the pointer has to
 * move onto it first, which shows it.
 */
@Stable
internal class ScrollbarReveal {
    /** Given to the scrollbar, which reports through it the pointer resting on it and dragging it. */
    val interactionSource = MutableInteractionSource()

    val alpha = Animatable(0f)

    /** Counts the pointer's moves and scrolls over the content; only its changes matter. */
    var pointerActivity by mutableIntStateOf(0)
}

@Composable
internal fun rememberScrollbarReveal(state: ScrollableState): ScrollbarReveal {
    val reveal = remember(state) { ScrollbarReveal() }
    val hovered by reveal.interactionSource.collectIsHoveredAsState()
    val dragged by reveal.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(reveal) {
        // The first value is the frame at rest as it appears, which leaves the bar hidden
        snapshotFlow { (state.isScrollInProgress || hovered || dragged) to reveal.pointerActivity }
            .drop(1)
            .collectLatest { (held, _) ->
                reveal.alpha.snapTo(1f)
                if (held) return@collectLatest
                delay(ScrollbarFadeDelayMillis.milliseconds)
                reveal.alpha.animateTo(0f, tween(ScrollbarFadeDurationMillis))
            }
    }
    return reveal
}

/** Shows [reveal]'s scrollbar while the pointer moves or scrolls over this frame around the scrolled content. */
internal fun Modifier.revealsScrollbar(reveal: ScrollbarReveal): Modifier = pointerInput(reveal) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent()
            if (event.type == PointerEventType.Move || event.type == PointerEventType.Scroll) {
                reveal.pointerActivity++
            }
        }
    }
}

internal fun Modifier.scrollbarReveal(reveal: ScrollbarReveal): Modifier = graphicsLayer { alpha = reveal.alpha.value }
