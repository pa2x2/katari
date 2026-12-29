package app.katari.presentation.kit.surface

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.katari.presentation.kit.focus.focusFramesShown
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

/** What a cover the pointer or the keyboard rests on has inside, for an [OpeningCover] that has this [modifier]. */
@Stable
class CoverRest internal constructor() {
    var inside by mutableStateOf<CoverInside?>(null)
        internal set

    internal val interactions = MutableInteractionSource()

    // By a pointer over it rather than by the window's, as a mouse can be plugged into a tablet at any time
    val modifier: Modifier = Modifier.hoverable(interactions)
}

/**
 * Asks [load] what a cover has inside once the mouse has rested on it, or the keyboard on its cell, for a moment, so
 * that moving across a grid neither opens nor loads anything. A null [load] keeps the cover shut, such as while titles
 * are being selected, and so does nothing to show inside.
 */
@Composable
fun rememberCoverRest(load: (suspend () -> CoverInside?)?): CoverRest {
    val rest = remember { CoverRest() }
    val currentLoad by rememberUpdatedState(load)
    val pointed by rest.interactions.collectIsHoveredAsState()
    val rested = load != null && (pointed || (LocalCoverStage.current.hasFocus && focusFramesShown()))
    LaunchedEffect(rested) {
        if (rested) {
            delay(RestTime)
            rest.inside = currentLoad?.invoke()
        } else {
            rest.inside = null
        }
    }
    return rest
}

private val RestTime = 300.milliseconds
