package app.katari.entry.interactions.book.document.reader.settings

import app.katari.entry.interactions.reader.settings.BookDocumentFirstLineIndent
import app.katari.entry.interactions.reader.settings.BookDocumentLetterSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentLineSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentMargins
import app.katari.entry.interactions.reader.settings.BookDocumentParagraphSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentReaderFont
import app.katari.entry.interactions.reader.settings.BookDocumentReaderSettings
import app.katari.entry.interactions.reader.settings.BookDocumentReaderTheme
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.BookDocumentTextAlignment
import app.katari.entry.interactions.reader.settings.BookDocumentTextWeight
import app.katari.entry.interactions.reader.settings.BookDocumentWordSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentWriting
import app.katari.entry.interactions.reader.settings.BookTextRule
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.tools.BookReaderTool
import app.katari.entry.viewer.chrome.ui.tap.DISABLED_TAP_ZONES
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum

internal class BookDocumentReaderPreferences(
    preferenceStore: PreferenceStore,
) {
    val readingMode = preferenceStore.getEnum(READING_MODE_KEY, BookDocumentReadingMode.SCROLL)
    val pageLayout = preferenceStore.getEnum(PAGE_LAYOUT_KEY, ReaderPageLayout.AUTOMATIC)
    val tapZones = preferenceStore.getInt(TAP_ZONES_KEY, DISABLED_TAP_ZONES)
    val tapInversion = preferenceStore.getInt(TAP_INVERSION_KEY, 0)
    val pageTurn = preferenceStore.getEnum(BookDocumentReaderSettings.PAGE_TURN_PREFERENCE_KEY, PageTurn.SLIDE)
    val volumeKeys = preferenceStore.getBoolean(VOLUME_KEYS_KEY, false)
    val invertVolumeKeys = preferenceStore.getBoolean(INVERT_VOLUME_KEYS_KEY, false)
    val theme: Preference<BookDocumentReaderTheme> = preferenceStore.getObjectFromString(
        THEME_MODE_KEY,
        BookDocumentReaderTheme.App,
        serializer = BookDocumentReaderTheme::id,
        deserializer = { BookDocumentReaderTheme.fromId(it) ?: BookDocumentReaderTheme.App },
    )
    val toolLayout: Preference<ViewerToolLayout<BookReaderTool>> = preferenceStore.getObjectFromString(
        TOOL_LAYOUT_KEY,
        BookReaderTool.catalogue.default,
        serializer = BookReaderTool.catalogue::encode,
        deserializer = BookReaderTool.catalogue::decode,
    )
    val savedColors: Preference<List<BookDocumentReaderTheme.Custom>> = preferenceStore.getObjectFromString(
        SAVED_COLORS_KEY,
        emptyList(),
        serializer = BookDocumentReaderTheme::encodeCustomList,
        deserializer = BookDocumentReaderTheme::decodeCustomList,
    )
    val textRules: Preference<List<BookTextRule>> = preferenceStore.getObjectFromString(
        TEXT_RULES_KEY,
        emptyList(),
        serializer = BookTextRule::encodeList,
        deserializer = BookTextRule::decodeList,
    )
    val publisherStyles: Preference<Boolean> = preferenceStore.getBoolean(PUBLISHER_STYLES_KEY, true)
    val textSizePercent: Preference<Int> = preferenceStore.getInt(
        TEXT_SIZE_PERCENT_KEY,
        BookDocumentReaderSettings.DEFAULT_TEXT_SIZE_PERCENT,
    )
    val font: Preference<BookDocumentReaderFont> = preferenceStore.getObjectFromString(
        FONT_KEY,
        BookDocumentReaderFont.Book,
        serializer = BookDocumentReaderFont::id,
        deserializer = { BookDocumentReaderFont.fromId(it) ?: BookDocumentReaderFont.Book },
    )
    val lineSpacing: Preference<BookDocumentLineSpacing> =
        preferenceStore.getEnum(LINE_SPACING_KEY, BookDocumentLineSpacing.BOOK)
    val paragraphSpacing: Preference<BookDocumentParagraphSpacing> =
        preferenceStore.getEnum(PARAGRAPH_SPACING_KEY, BookDocumentParagraphSpacing.BOOK)
    val firstLineIndent: Preference<BookDocumentFirstLineIndent> =
        preferenceStore.getEnum(FIRST_LINE_INDENT_KEY, BookDocumentFirstLineIndent.BOOK)
    val letterSpacing: Preference<BookDocumentLetterSpacing> =
        preferenceStore.getEnum(LETTER_SPACING_KEY, BookDocumentLetterSpacing.BOOK)
    val textWeight: Preference<BookDocumentTextWeight> =
        preferenceStore.getEnum(TEXT_WEIGHT_KEY, BookDocumentTextWeight.REGULAR)
    val wordSpacing: Preference<BookDocumentWordSpacing> =
        preferenceStore.getEnum(WORD_SPACING_KEY, BookDocumentWordSpacing.BOOK)
    val margins: Preference<BookDocumentMargins> = preferenceStore.getEnum(MARGINS_KEY, BookDocumentMargins.BOOK)
    val hyphenation: Preference<Boolean> = preferenceStore.getBoolean(HYPHENATION_KEY, true)
    val readings: Preference<Boolean> = preferenceStore.getBoolean(READINGS_KEY, true)
    val writing: Preference<BookDocumentWriting> = preferenceStore.getEnum(WRITING_KEY, BookDocumentWriting.BOOK)
    val textAlignment: Preference<BookDocumentTextAlignment> =
        preferenceStore.getEnum(TEXT_ALIGNMENT_KEY, BookDocumentTextAlignment.BOOK)
    val keepScreenAlive: Preference<Boolean> = preferenceStore.getBoolean(
        KEEP_SCREEN_ALIVE_KEY,
        BookDocumentReaderSettings.DEFAULT_KEEP_SCREEN_ALIVE,
    )
    val showStatusBar: Preference<Boolean> = preferenceStore.getBoolean(SHOW_STATUS_BAR_KEY, false)
    val showTimeAndBattery: Preference<Boolean> = preferenceStore.getBoolean(SHOW_TIME_AND_BATTERY_KEY, false)
    val showNavigationBar: Preference<Boolean> = preferenceStore.getBoolean(SHOW_NAVIGATION_BAR_KEY, false)
    val showTextSelectionMenu: Preference<Boolean> = preferenceStore.getBoolean(SHOW_TEXT_SELECTION_MENU_KEY, true)
    val showReadingProgress: Preference<Boolean> = preferenceStore.getBoolean(SHOW_READING_PROGRESS_KEY, true)
    val readingProgressStyle: Preference<BookDocumentReaderProgressStyle> =
        preferenceStore.getEnum(READING_PROGRESS_STYLE_KEY, BookDocumentReaderProgressStyle.PERCENTAGE)
    val chapterTransitionMode: Preference<ChapterTransitionMode> = preferenceStore.getEnum(
        CHAPTER_TRANSITION_MODE_KEY,
        ChapterTransitionMode.ALWAYS,
    )

    /** Whether the guide to the mouse and keys was dismissed in this profile, which shows it only until then. */
    val inputGuideShown: Preference<Boolean> = preferenceStore.getBoolean(INPUT_GUIDE_SHOWN_KEY, false)

    companion object {
        const val READING_MODE_KEY = "book_document_reader_reading_mode"
        const val PAGE_LAYOUT_KEY = "book_document_reader_page_layout"
        const val CHAPTER_TRANSITION_MODE_KEY = "book_document_reader_chapter_transition"
        const val TAP_ZONES_KEY = "book_document_reader_tap_zones"
        const val TAP_INVERSION_KEY = "book_document_reader_tap_inversion"
        const val VOLUME_KEYS_KEY = "book_document_reader_volume_keys"
        const val INVERT_VOLUME_KEYS_KEY = "book_document_reader_invert_volume_keys"
        const val KEY_PREFIX = "book_document_reader_"
        const val THEME_MODE_KEY = "book_document_reader_theme_mode"
        const val SAVED_COLORS_KEY = "book_document_reader_saved_colors"
        const val TOOL_LAYOUT_KEY = "book_document_reader_tool_layout"
        const val PUBLISHER_STYLES_KEY = "book_document_reader_publisher_styles"
        const val TEXT_RULES_KEY = "book_document_reader_text_rules"
        const val TEXT_SIZE_PERCENT_KEY = "book_document_reader_text_size_percent"
        const val FONT_KEY = "book_document_reader_font"
        const val LINE_SPACING_KEY = "book_document_reader_line_spacing"
        const val PARAGRAPH_SPACING_KEY = "book_document_reader_paragraph_spacing"
        const val FIRST_LINE_INDENT_KEY = "book_document_reader_first_line_indent"
        const val LETTER_SPACING_KEY = "book_document_reader_letter_spacing"
        const val TEXT_WEIGHT_KEY = "book_document_reader_text_weight"
        const val WORD_SPACING_KEY = "book_document_reader_word_spacing"
        const val MARGINS_KEY = "book_document_reader_margins"
        const val HYPHENATION_KEY = "book_document_reader_hyphenation"
        const val READINGS_KEY = "book_document_reader_readings"
        const val WRITING_KEY = "book_document_reader_writing"
        const val TEXT_ALIGNMENT_KEY = "book_document_reader_text_alignment"
        const val KEEP_SCREEN_ALIVE_KEY = "book_document_reader_keep_screen_alive"
        const val SHOW_STATUS_BAR_KEY = "book_document_reader_show_status_bar"
        const val SHOW_TIME_AND_BATTERY_KEY = "book_document_reader_show_time_and_battery"
        const val SHOW_NAVIGATION_BAR_KEY = "book_document_reader_show_navigation_bar"
        const val SHOW_TEXT_SELECTION_MENU_KEY = "book_document_reader_show_text_selection_menu"
        const val SHOW_READING_PROGRESS_KEY = "book_document_reader_show_reading_progress"
        const val READING_PROGRESS_STYLE_KEY = "book_document_reader_reading_progress_style"
        const val INPUT_GUIDE_SHOWN_KEY = "book_document_reader_input_guide_shown"
    }
}
