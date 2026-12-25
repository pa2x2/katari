package app.katari.entry.interactions.reader.tools

import app.katari.entry.viewer.settings.tools.ViewerToolCatalogue
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import dev.icerock.moko.resources.StringResource
import tachiyomi.i18n.*

/** The manga reader's tools, which a profile arranges across its bars and menu. Stored by name: never rename one. */
enum class MangaReaderTool(val title: StringResource) {
    Library(MR.strings.add_to_library),
    Bookmark(MR.strings.action_bookmark),
    ReadingMode(MR.strings.pref_category_reading_mode),
    AutoScroll(MR.strings.pref_auto_scroll),
    Music(MR.strings.pref_chapter_music),
    TableOfContents(MR.strings.reader_table_of_contents),
    TranslateText(MR.strings.reader_text_translate),
    CropBorders(MR.strings.pref_crop_borders),
    Rotation(MR.strings.rotation_type),
    Upscaling(MR.strings.pref_image_upscaling),
    Settings(MR.strings.label_settings),
    ShiftPages(MR.strings.action_shift_pages),
    OpenInWebView(MR.strings.action_open_in_web_view),
    OpenInBrowser(MR.strings.action_open_in_browser),
    Share(MR.strings.action_share),
    ;

    companion object {
        /** The row's tools run from the most used to the least, so a narrow window moves the least used out first. */
        val catalogue = ViewerToolCatalogue(
            default = ViewerToolLayout(
                topBar = listOf(Library, Bookmark),
                bottomRow = listOf(
                    ReadingMode,
                    AutoScroll,
                    Music,
                    TableOfContents,
                    TranslateText,
                    CropBorders,
                    Rotation,
                    Upscaling,
                    Settings,
                ),
                menu = listOf(ShiftPages, OpenInWebView, OpenInBrowser, Share),
                notShown = emptyList(),
            ),
            barOnly = setOf(Settings),
        )
    }
}
