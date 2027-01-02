package app.katari.desktop.di

import app.katari.desktop.window.WindowPlatformContext
import app.katari.entry.interactions.reader.window.BookReader
import app.katari.entry.interactions.reader.window.BookReaderDestination
import app.katari.entry.interactions.reader.window.MangaReader
import app.katari.entry.interactions.reader.window.MangaReaderDestination
import app.katari.ui.viewer.ReaderScreens
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.Provides
import eu.kanade.tachiyomi.ui.webview.WebViewDestination

@BindingContainer
object ReaderBindings {
    @Provides
    internal fun readerScreens(
        mangaReader: MangaReader,
        bookReader: BookReader,
        webView: WebViewDestination,
    ): ReaderScreens = ReaderScreens(mangaReader, bookReader, webView) { context ->
        checkNotNull((context as? WindowPlatformContext)?.navigator) {
            "The readers open only from a window that shows the app's screens"
        }
    }

    @Provides
    fun mangaReaderDestination(readers: ReaderScreens): MangaReaderDestination = readers

    @Provides
    fun bookReaderDestination(readers: ReaderScreens): BookReaderDestination = readers
}
