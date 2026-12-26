package app.katari.entry.interactions.book.document.reader

import androidx.compose.ui.geometry.Rect
import app.katari.core.platform.PlatformContext
import app.katari.entry.interactions.source.EntryChildWebViewAction
import app.katari.entry.interactions.source.EntryChildWebViewResolution

/**
 * What the book reader gets from the platform that hosts it: what the platform does its own way, what it can't do, and
 * the actions that reach outside the reader.
 */
internal class BookDocumentReaderHost(
    /** The window the reader is in, for its strings and the links and pictures it hands out. */
    val context: PlatformContext,
    /** What the chapter's web menu offers, which leaves out what the platform can't do, such as sharing on desktop. */
    val webViewActions: List<EntryChildWebViewAction>,
    /** Shows a short message about what the reader just did, outside its own snackbars. */
    val showMessage: (message: String, long: Boolean) -> Unit,
    val onClose: () -> Unit,
    /** Leaves the reader for the details page of the title it shows. */
    val onOpenEntry: () -> Unit,
    /** Leaves the reader for another title, picked at the end of the one it shows. */
    val onOpenRelated: (entryId: Long) -> Unit,
    /** Opens the chapter's web page as [EntryChildWebViewAction] says, titled with the book's title. */
    val onChildWebViewAction: (EntryChildWebViewAction, EntryChildWebViewResolution.Available, title: String?) -> Unit,
    /** The reader's own settings screen, from the settings sheet's menu. */
    val onOpenDefaultSettings: () -> Unit,
    /** The profile's text rules, from the settings sheet's menu. */
    val onOpenTextRules: () -> Unit,
    /**
     * Opens the reader again where it is, with a new controller over the same retained sessions, as changed text rules
     * apply to chapters only as they open.
     */
    val onReopen: () -> Unit,
    /** Where the translation popup is on screen, or null once it closes. */
    val onTranslationPopupBoundsChanged: (Rect?) -> Unit,
)
