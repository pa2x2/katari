package app.katari.entry.viewer.chrome.ui.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.awt.LocalAwtWindow
import java.awt.Frame
import java.awt.Window
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.WindowEvent
import java.awt.event.WindowStateListener

@Composable
internal actual fun windowShown(): Boolean? {
    val window = LocalAwtWindow.current ?: return null
    return rememberWindowShown(window).value
}

@Composable
private fun rememberWindowShown(window: Window) = remember(window) { mutableStateOf(window.isShownOnScreen) }
    .also { shown ->
        DisposableEffect(window) {
            val stateListener = WindowStateListener { _: WindowEvent -> shown.value = window.isShownOnScreen }
            val componentListener = object : ComponentAdapter() {
                override fun componentShown(event: ComponentEvent) {
                    shown.value = window.isShownOnScreen
                }

                override fun componentHidden(event: ComponentEvent) {
                    shown.value = window.isShownOnScreen
                }
            }
            window.addWindowStateListener(stateListener)
            window.addComponentListener(componentListener)
            onDispose {
                window.removeWindowStateListener(stateListener)
                window.removeComponentListener(componentListener)
            }
        }
    }

private val Window.isShownOnScreen: Boolean
    get() = isShowing && (this !is Frame || extendedState and Frame.ICONIFIED == 0)
