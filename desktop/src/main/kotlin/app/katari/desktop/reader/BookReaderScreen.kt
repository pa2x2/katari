package app.katari.desktop.reader

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import app.katari.desktop.viewer.ViewerScreen
import app.katari.entry.interactions.media.session.ViewerScreenNames
import app.katari.entry.interactions.reader.window.BookReaderWindowRequest
import app.katari.presentation.kit.navigation.FullWindowContent
import app.katari.telemetry.NamedScreen
import app.katari.ui.telemetry.ReportEntryType
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.source.entry.EntryType

/**
 * The book reader's place in the window's navigation: the dock steps aside, back leaves it, and screens it opens go
 * over it. It holds the app's [WindowBookReader] rather than reading it from the graph, as the desktop window never
 * restores its navigation from saved state.
 */
internal class BookReaderScreen(
    private val request: BookReaderWindowRequest,
    private val windowReader: WindowBookReader,
) : Screen(), NamedScreen, ViewerScreen {
    override val shownScreenName get() = ViewerScreenNames.BOOK_READER

    @Composable
    override fun Content() {
        ReportEntryType(this, EntryType.BOOK)
        val navigator = LocalNavigator.currentOrThrow
        val navigation = remember(navigator) {
            WindowBookReaderNavigation(navigator, this, windowReader.webViewDestination)
        }
        FullWindowContent(Modifier.fillMaxSize()) { windowReader.reader.Content(request, navigation) }
    }
}
