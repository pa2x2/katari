package app.katari.entry.interactions.book.document.reader.tools

import androidx.compose.runtime.Composable
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.tools.BookReaderTool
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolItem
import app.katari.entry.viewer.chrome.ui.tools.ViewerToolState
import app.katari.entry.viewer.chrome.ui.tools.libraryToolItem
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.automirroredrounded.ViewList
import app.katari.icons.materialsymbols.rounded.Bookmark
import app.katari.icons.materialsymbols.rounded.Search
import app.katari.icons.materialsymbols.rounded.Settings
import app.katari.icons.materialsymbols.roundedfilled.Bookmark
import tachiyomi.domain.entry.model.Entry
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The book reader's tools as they are now. Each web page action the platform can't carry out is left out, so it shows
 * nowhere, arranging included.
 */
@Composable
internal fun bookReaderToolItems(
    /** The title being read while it is always one chapter; null for a series. */
    singleTitle: Entry?,
    onToggleLibrary: () -> Unit,
    bookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onOpenSearch: () -> Unit,
    readingMode: BookDocumentReadingMode,
    onClickReadingMode: () -> Unit,
    /** Whether there are chapters or parts of one to list. */
    hasContents: Boolean,
    onClickTableOfContents: () -> Unit,
    onClickSettings: () -> Unit,
    childWebView: EntryChildWebViewResolution.Available?,
    /** The web page actions the platform can carry out. */
    webViewActions: List<EntryChildWebViewAction>,
    onChildWebViewAction: (EntryChildWebViewAction, EntryChildWebViewResolution.Available) -> Unit,
): List<ViewerToolItem<BookReaderTool>> = buildList {
    add(libraryToolItem(BookReaderTool.Library, singleTitle, onToggleLibrary))
    add(
        ViewerToolItem(
            tool = BookReaderTool.Bookmark,
            icon = if (bookmarked) MaterialSymbols.RoundedFilled.Bookmark else MaterialSymbols.Rounded.Bookmark,
            name = stringResource(BookReaderTool.Bookmark.title),
            onClick = onToggleBookmark,
            state = ViewerToolState.Switch(bookmarked),
        ),
    )
    add(
        ViewerToolItem(
            tool = BookReaderTool.Search,
            icon = MaterialSymbols.Rounded.Search,
            name = stringResource(BookReaderTool.Search.title),
            onClick = onOpenSearch,
        ),
    )
    add(
        ViewerToolItem(
            tool = BookReaderTool.ReadingMode,
            icon = readingMode.icon,
            name = stringResource(BookReaderTool.ReadingMode.title),
            onClick = onClickReadingMode,
            state = ViewerToolState.Choice(stringResource(readingMode.stringRes)),
        ),
    )
    add(
        ViewerToolItem(
            tool = BookReaderTool.TableOfContents,
            icon = MaterialSymbols.AutoMirroredRounded.ViewList,
            name = stringResource(BookReaderTool.TableOfContents.title),
            onClick = onClickTableOfContents,
            available = hasContents,
        ),
    )
    add(
        ViewerToolItem(
            tool = BookReaderTool.Settings,
            icon = MaterialSymbols.Rounded.Settings,
            name = stringResource(BookReaderTool.Settings.title),
            onClick = onClickSettings,
        ),
    )
    webViewActions.forEach { action ->
        val tool = when (action) {
            EntryChildWebViewAction.OPEN_IN_WEB_VIEW -> BookReaderTool.OpenInWebView
            EntryChildWebViewAction.OPEN_IN_BROWSER -> BookReaderTool.OpenInBrowser
            EntryChildWebViewAction.SHARE -> BookReaderTool.Share
        }
        add(
            ViewerToolItem(
                tool = tool,
                icon = action.icon,
                name = stringResource(tool.title),
                onClick = { childWebView?.let { onChildWebViewAction(action, it) } },
                available = childWebView != null,
            ),
        )
    }
}
