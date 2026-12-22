package app.katari.entry.interactions.reader.tools

import app.katari.entry.viewer.settings.tools.ViewerToolCatalogue
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** The book reader's tools, which a profile arranges across its bars and menu. Stored by name: never rename one. */
enum class BookReaderTool(val title: StringResource) {
    Library(MR.strings.add_to_library),
    Bookmark(MR.strings.action_bookmark),
    Search(MR.strings.action_search),
    ReadingMode(MR.strings.pref_category_reading_mode),
    TableOfContents(MR.strings.reader_table_of_contents),
    Settings(MR.strings.label_settings),
    OpenInWebView(MR.strings.action_open_in_web_view),
    OpenInBrowser(MR.strings.action_open_in_browser),
    Share(MR.strings.action_share),
    ;

    companion object {
        val catalogue = ViewerToolCatalogue(
            default = ViewerToolLayout(
                topBar = listOf(Library, Bookmark, Search),
                bottomRow = listOf(ReadingMode, TableOfContents, Settings),
                menu = listOf(OpenInWebView, OpenInBrowser, Share),
                notShown = emptyList(),
            ),
            barOnly = setOf(Settings),
        )
    }
}
