package app.katari.entry.interactions.book.document.reader

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.book.document.reader.search.BookDocumentChapterSearch
import app.katari.entry.interactions.book.document.reader.search.BookDocumentReaderSearchBar
import app.katari.entry.interactions.reader.tools.BookReaderTool
import app.katari.entry.viewer.chrome.ui.bars.ReaderChromeTopBar
import app.katari.entry.viewer.chrome.ui.bars.viewerSubtitle
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolsState
import tachiyomi.domain.entry.model.numberLabel
import tachiyomi.i18n.*

/** The book and chapter with the reader's top bar tools, or the search bar while [search] is open. */
@Composable
internal fun BookDocumentReaderTopBar(
    state: BookDocumentReaderState,
    search: BookDocumentChapterSearch,
    onStepSearch: (forward: Boolean) -> Unit,
    onSearchAllChapters: () -> Unit,
    onCloseSearch: () -> Unit,
    tools: ViewerToolsState<BookReaderTool>,
    toolItems: List<ViewerToolItem<BookReaderTool>>,
    onOpenEntry: () -> Unit,
    onClose: () -> Unit,
) {
    if (search.query != null) {
        BookDocumentReaderSearchBar(
            search = search,
            oneChapter = state.hasOneChapter,
            onStep = onStepSearch,
            onSearchAllChapters = onSearchAllChapters,
            onClose = onCloseSearch,
        )
        return
    }
    val chapter = state.window.current
    ReaderChromeTopBar(
        title = state.entryTitle,
        onOpenTitle = onOpenEntry,
        subtitle = viewerSubtitle(
            title = state.entryTitle,
            name = chapter.name.takeUnless { state.singleTitle },
            number = chapter.numberLabel,
            numberLabel = MR.strings.display_mode_chapter,
        ),
        navigateUp = onClose,
        tools = tools,
        toolItems = toolItems,
    )
}
