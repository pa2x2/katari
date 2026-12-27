package app.katari.presentation.kit.gesture

import androidx.compose.ui.input.pointer.PointerInputChange

/**
 * Whether the pointer ended without being let go, as when Android takes a swipe from the edge over as Back. Compose
 * reports it as a release that is already consumed, so a gesture that acts on release checks this first, before it
 * consumes the change itself.
 */
fun PointerInputChange.isTakenAway(): Boolean = previousPressed && !pressed && isConsumed
