package app.katari.ui.viewer

import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.media.session.ViewerScreenNames
import app.katari.entry.interactions.reader.window.BookReader
import app.katari.entry.interactions.reader.window.BookReaderDestination
import app.katari.entry.interactions.reader.window.BookReaderWindowRequest
import app.katari.entry.interactions.reader.window.MangaReader
import app.katari.entry.interactions.reader.window.MangaReaderDestination
import app.katari.entry.interactions.reader.window.MangaReaderRequest
import cafe.adriel.voyager.navigator.Navigator
import eu.kanade.tachiyomi.source.entry.EntryType
import eu.kanade.tachiyomi.ui.webview.WebViewDestination

/**
 * The readers in the app's own window, each a screen of its navigation ([navigatorOf]) that the reader fills: for a
 * platform that gives them no window of their own. A chapter opened while a reader is on top, as from a notification,
 * takes its place.
 */
class ReaderScreens(
    private val mangaReader: MangaReader,
    private val bookReader: BookReader,
    private val webView: WebViewDestination,
    private val navigatorOf: (PlatformContext) -> Navigator,
) : MangaReaderDestination, BookReaderDestination {
    override fun open(context: PlatformContext, request: MangaReaderRequest) = show(
        context,
        ReaderScreen(ViewerScreenNames.MANGA_READER, EntryType.MANGA, webView) { navigation ->
            mangaReader.Content(request, navigation, window = null)
        },
    )

    override fun open(context: PlatformContext, request: BookReaderWindowRequest) = show(
        context,
        ReaderScreen(ViewerScreenNames.BOOK_READER, EntryType.BOOK, webView) { navigation ->
            bookReader.Content(request, navigation, window = null)
        },
    )

    private fun show(context: PlatformContext, screen: ReaderScreen) {
        val navigator = navigatorOf(context)
        if (navigator.lastItem is ReaderScreen) navigator.replace(screen) else navigator.push(screen)
    }
}
