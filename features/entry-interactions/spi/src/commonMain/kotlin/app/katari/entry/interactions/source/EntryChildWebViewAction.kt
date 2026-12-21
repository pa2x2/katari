package app.katari.entry.interactions.source

import androidx.compose.ui.graphics.vector.ImageVector
import app.katari.icons.materialsymbols.MaterialSymbols
import app.katari.icons.materialsymbols.rounded.OpenInBrowser
import app.katari.icons.materialsymbols.rounded.Public
import app.katari.icons.materialsymbols.rounded.Share

/**
 * What a viewer can do with the web page of the child it shows, each the viewer's tool where the host offers it
 * ([EntryChildWebViewActions.offered]) and the [EntryWebViewFeature] resolves the page. The viewer's tool names it.
 */
enum class EntryChildWebViewAction(val icon: ImageVector) {
    OPEN_IN_WEB_VIEW(MaterialSymbols.Rounded.Public),
    OPEN_IN_BROWSER(MaterialSymbols.Rounded.OpenInBrowser),
    SHARE(MaterialSymbols.Rounded.Share),
}
