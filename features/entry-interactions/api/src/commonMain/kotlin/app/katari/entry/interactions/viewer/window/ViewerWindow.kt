package app.katari.entry.interactions.viewer.window

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.KeyEvent
import app.katari.entry.interactions.reader.settings.ReaderOrientation

/**
 * What a viewer asks of a window that is the device's whole screen, as a phone's is. A platform whose windows share the
 * screen hosts its viewers without one.
 */
interface ViewerWindow {
    /** Shows the system's bars as [bars] says from now on, or as the app's other screens do for null. */
    fun showBars(bars: ViewerBars?)

    fun turnTo(orientation: ReaderOrientation)

    /** Lights the screen at [brightness], from just above 0 to 1, or as the system does for null. */
    fun setBrightness(brightness: Float?)

    /**
     * Gives [onKey] the window's keys before the control that is focused, which gets those it returns false for, until
     * the result is closed. For a window without the app's keyboard shortcuts.
     */
    fun takeKeys(onKey: (KeyEvent) -> Boolean): AutoCloseable

    /** Keeps the system's floating toolbar over selected text off [bounds] in the window too, until they are null. */
    fun keepSelectionToolbarOff(bounds: Rect?)

    /** The web page of what is shown, or null without one, which the system's assistant is told when asked about it. */
    fun setWebPage(url: String?)
}

/** Which of the system's bars show over a viewer, and how light what lies under them is. */
data class ViewerBars(
    val statusBar: Boolean,
    val navigationBar: Boolean,
    /** Null for the app's own background. */
    val contentIsLight: Boolean?,
    /** Pictures move under the bars, so only their own light tells where they are; [contentIsLight] is for around them. */
    val overPictures: Boolean,
)
