package app.katari.entry.interactions.reader.window

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.viewer.window.ViewerNavigation
import app.katari.entry.interactions.viewer.window.ViewerWindow

/** The book reader, which the app's [BookReaderDestination] shows. */
interface BookReader {
    /**
     * The reader for [request], filling the screen it is composed in and leaving through [navigation]. [window] is the
     * one it is in, where that is the device's screen.
     */
    @Composable
    fun Content(request: BookReaderWindowRequest, navigation: ViewerNavigation, window: ViewerWindow?)
}
