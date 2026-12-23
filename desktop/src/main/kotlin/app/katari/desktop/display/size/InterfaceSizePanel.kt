package app.katari.desktop.display.size

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.round
import app.katari.presentation.kit.shortcut.LocalKeyboardShortcuts
import app.katari.presentation.kit.surface.OverlayPanel
import app.katari.presentation.kit.surface.OverlayStyle
import app.katari.presentation.kit.theme.KatariTheme
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.PreferenceStepper

/**
 * The interface size's stepper held where it was pressed. Its own row grows and moves with everything else, so a
 * second press at the same spot would miss the button; the panel keeps the place and size the stepper had until the
 * pointer leaves it. It is drawn over the window rather than from the row, which a larger size may scroll out of view.
 */
@SingleIn(AppScope::class)
@Inject
class InterfaceSizePanel {
    internal var held by mutableStateOf<HeldStepper?>(null)
        private set

    /** Opens over [pointer]'s stepper if the pointer is what stepped it. Keys and a typed size leave it closed. */
    fun openUnder(pointer: StepperPointer, item: Preference.PreferenceItem.StepperPreference) {
        if (pointer.isOverButton) held = HeldStepper(item, pointer.positionInRoot, pointer.density)
    }

    internal fun close() {
        held = null
    }
}

internal class HeldStepper(
    val item: Preference.PreferenceItem.StepperPreference,
    val positionInRoot: Offset,
    val density: Density,
)

/** Shows [panel] over [content], which fills the window. */
@Composable
fun InterfaceSizePanelHost(panel: InterfaceSizePanel, content: @Composable () -> Unit) {
    val held = panel.held
    var bounds by remember(held) { mutableStateOf<Rect?>(null) }
    var pointerLeft by remember(held) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(held) {
                if (held == null) return@pointerInput
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val position = event.changes.first().position
                        pointerLeft = event.type == PointerEventType.Exit || bounds?.contains(position) == false
                    }
                }
            },
    ) {
        content()
        if (held != null) {
            // A size being typed is not lost to the pointer moving out of the way
            val typing = LocalKeyboardShortcuts.current?.isTyping == true
            LaunchedEffect(held, pointerLeft, typing) {
                if (pointerLeft && !typing) panel.close()
            }
            CompositionLocalProvider(LocalDensity provides held.density) {
                val padding = KatariTheme.spacing.s
                OverlayPanel(
                    style = OverlayStyle.Raised,
                    modifier = Modifier
                        .align(AbsoluteAlignment.TopLeft)
                        .absoluteOffset { (held.positionInRoot - Offset(padding.toPx(), padding.toPx())).round() }
                        .onGloballyPositioned { bounds = it.boundsInRoot() },
                ) {
                    PreferenceStepper(held.item, Modifier.padding(padding))
                }
            }
        }
    }
}
