package eu.kanade.tachiyomi.ui.reader.viewer

import app.katari.entry.interactions.manga.reader.text.surface.MangaPageTextSurface
import eu.kanade.tachiyomi.ui.reader.model.ReaderPage
import eu.kanade.tachiyomi.ui.reader.model.ViewerChapters
import eu.kanade.tachiyomi.ui.reader.viewer.key.ReaderKeyCommand

/** The viewer showing the pages in one reading mode, as the reader drives it on every platform. */
internal interface ReaderViewer {
    /** Called when leaving the reader or swapping viewers. */
    fun destroy() {}

    fun setChapters(chapters: ViewerChapters)

    fun moveToPage(page: ReaderPage)

    /** Pages this viewer currently shows to the reader, for text features. */
    fun visibleTextSurfaces(): List<MangaPageTextSurface>

    /** Pages this viewer has loaded around the visible ones, for text features that work ahead of the reader. */
    fun preloadedTextSurfaces(): List<MangaPageTextSurface>

    fun supportsAutoScroll(): Boolean = false

    fun startAutoScroll(speed: Int) {}

    fun updateAutoScrollSpeed(speed: Int) {}

    fun stopAutoScroll() {}

    /**
     * Where the pages sit on screen, read from snapshot state: it changes while they scroll, turn, pan or zoom, and
     * stays equal while they hold still.
     */
    fun pagesPlacement(): Any

    /** Turns, scrolls or zooms as a key's [command] about pages says. */
    fun onPageKey(command: ReaderKeyCommand)

    /** Moves a spread of two pages on by one page, so the pages pair the other way. Viewers without spreads ignore it. */
    fun shiftPages() {}

    /**
     * Whether each page this viewer shows carries its own number, which then moves with it, so the reader draws none
     * over the pages.
     */
    val pagesCarryNumbers: Boolean get() = false
}
