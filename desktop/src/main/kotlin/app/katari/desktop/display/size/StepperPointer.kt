package app.katari.desktop.display.size

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize

/** Where a stepper drawn at [density] sits and whether the pointer is over one of its buttons ([tracksStepper]). */
class StepperPointer(val density: Density) {
    var positionInRoot = Offset.Zero
        internal set
    internal var size = IntSize.Zero

    /** Within the stepper; null while the pointer is elsewhere. */
    internal var hover: Offset? = null

    /** The buttons are the squares at the stepper's two ends, with the value between them. */
    val isOverButton: Boolean
        get() = hover?.let { it.x < size.height || it.x > size.width - size.height } == true
}

fun Modifier.tracksStepper(pointer: StepperPointer): Modifier =
    onGloballyPositioned {
        pointer.positionInRoot = it.positionInRoot()
        pointer.size = it.size
    }.pointerInput(pointer) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                pointer.hover = event.changes.first().position.takeIf { event.type != PointerEventType.Exit }
            }
        }
    }
