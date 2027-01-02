package app.katari.presentation.kit.pointer

import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed

/**
 * Which mouse button an event pressed or let go, for a pointer input that hands it every event in turn ([follow]).
 * Compose says so itself only on the desktop, so it is told from the buttons held before the event.
 */
class MouseButtonChanges {
    private var primaryHeld = false
    private var secondaryHeld = false

    var primaryPressed = false
        private set
    var primaryReleased = false
        private set
    var secondaryPressed = false
        private set

    fun follow(event: PointerEvent) {
        val primary = event.buttons.isPrimaryPressed
        val secondary = event.buttons.isSecondaryPressed
        primaryPressed = primary && !primaryHeld
        primaryReleased = !primary && primaryHeld
        secondaryPressed = secondary && !secondaryHeld
        primaryHeld = primary
        secondaryHeld = secondary
    }
}
