package app.katari.desktop.linux.display.backend

import app.katari.desktop.display.backend.DisplayBackend
import app.katari.desktop.display.scroll.natural.TouchpadPreferences
import app.katari.desktop.display.size.SessionScale
import app.katari.desktop.linux.display.scroll.PreciseScrolling
import app.katari.desktop.linux.display.scroll.natural.SystemNaturalScrolling
import app.katari.desktop.linux.display.scroll.natural.TouchpadScrollDirection
import app.katari.desktop.linux.display.x11.X11LaunchHandover
import app.katari.desktop.linux.display.x11.X11PointerButtons
import app.katari.desktop.linux.display.x11.X11ScrollMotions
import app.katari.desktop.linux.display.x11.X11TouchpadPinches
import app.katari.desktop.linux.display.x11.X11WindowClass
import app.katari.desktop.linux.display.x11.isX11Toolkit
import app.katari.desktop.window.WindowThreadQueue
import app.katari.presentation.kit.pointer.TouchpadPinch
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.awt.EventQueue
import java.awt.Frame
import java.awt.Window

/**
 * Linux: AWT on X11, which a Wayland session runs through XWayland, with Compose drawing on the GPU. The windows are
 * named after [applicationId] as their `WM_CLASS`, as the app's desktop entry is, so the desktop shows them as the
 * app's.
 */
internal class LinuxDisplayBackend(
    private val applicationId: String,
    private val sessionScale: SessionScale,
    private val touchpadPreferences: TouchpadPreferences,
) : DisplayBackend {
    private val naturalScrolling = SystemNaturalScrolling()

    override val systemNaturalScrolling: StateFlow<Boolean?> = naturalScrolling.natural

    override fun start() {
        X11WindowClass.set(applicationId)
        WindowThreadQueue.install(if (isX11Toolkit()) X11PointerButtons::asComposeExpects else { event -> event })
    }

    /**
     * The launch's token goes to the window manager as the window's startup id, which tells it that the click that
     * started the launch asks for the window.
     */
    override fun bringForward(window: Frame, activationToken: String?) {
        if (window.extendedState and Frame.ICONIFIED != 0) {
            window.extendedState = window.extendedState and Frame.ICONIFIED.inv()
        }
        if (activationToken != null) X11LaunchHandover.handOver(window, activationToken)
        window.toFront()
    }

    override fun touchpadPinches(window: Window): Flow<TouchpadPinch>? = X11TouchpadPinches.over(window)

    override fun preciseScrolling(window: Window): AutoCloseable? {
        val scrolling = PreciseScrolling(window, sessionScale.pixelsPerDp) {
            TouchpadScrollDirection.of(naturalScrolling.natural.value, touchpadPreferences.naturalScrolling.get())
        }
        val motions = X11ScrollMotions.over(
            window,
            pointerOver = window.mousePosition != null,
            onTouchpads = naturalScrolling::on,
        ) { motion ->
            EventQueue.invokeLater { scrolling.on(motion) }
        } ?: return null
        return AutoCloseable {
            motions.close()
            scrolling.close()
        }
    }
}
