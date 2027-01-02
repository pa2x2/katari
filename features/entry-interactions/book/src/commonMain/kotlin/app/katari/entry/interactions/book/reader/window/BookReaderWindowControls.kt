package app.katari.entry.interactions.book.reader.window

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderController
import app.katari.entry.interactions.book.document.reader.BookDocumentReaderSurfaceState
import app.katari.entry.interactions.reader.settings.BookDocumentReaderTheme
import app.katari.entry.interactions.viewer.window.ViewerBars
import app.katari.entry.interactions.viewer.window.ViewerWindow

/** Has [window] follow the reader: its menu, its settings for the screen and the chapter's web page. */
@Composable
internal fun BookReaderWindowControls(window: ViewerWindow, controller: BookDocumentReaderController) {
    val bars = controller.bars()
    DisposableEffect(window, bars) {
        window.showBars(bars)
        onDispose {}
    }
    val webPage = controller.readerState?.childWebView?.url
    SideEffect { window.setWebPage(webPage) }
}

/** Null while the reader shows no book. */
@Composable
private fun BookDocumentReaderController.bars(): ViewerBars? {
    val settings = settingBindings
    if (surfaceState != BookDocumentReaderSurfaceState.Ready || settings == null) return null
    val menuVisible = readerState?.chromeVisible == true
    val showStatusBar = settings.showStatusBar.state.collectAsState().value.effectiveValue
    val showNavigationBar = settings.showNavigationBar.state.collectAsState().value.effectiveValue
    return ViewerBars(
        statusBar = menuVisible || showStatusBar,
        navigationBar = menuVisible || showNavigationBar,
        contentIsLight = settings.theme.state.collectAsState().value.effectiveValue.isLight(),
        overPictures = false,
    )
}

/** Null for the app theme, whose own light or dark look decides. */
private fun BookDocumentReaderTheme.isLight(): Boolean? = when (this) {
    BookDocumentReaderTheme.App -> null
    BookDocumentReaderTheme.Paper, BookDocumentReaderTheme.Ink -> true
    BookDocumentReaderTheme.Dusk, BookDocumentReaderTheme.Black -> false
    is BookDocumentReaderTheme.Custom -> Color(background).luminance() >= LIGHT_PAGE_LUMINANCE
}

private const val LIGHT_PAGE_LUMINANCE = 0.5f
