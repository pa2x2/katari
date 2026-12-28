package app.katari.entry.interactions.reader.settings

import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.tools.BookReaderTool
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.ViewerSettingDefinition
import app.katari.entry.viewer.settings.ViewerSettingsProvider
import app.katari.entry.viewer.settings.tools.ViewerToolLayout
import tachiyomi.core.common.preference.Preference

interface BookDocumentReaderSettings : ViewerSettingsProvider {
    val readingModeSetting: ViewerSettingDefinition<BookDocumentReadingMode>
    val pageLayoutSetting: ViewerSettingDefinition<ReaderPageLayout>
    val tapZonesSetting: ViewerSettingDefinition<Int>
    val tapInversionSetting: ViewerSettingDefinition<Int>
    val pageTurnSetting: ViewerSettingDefinition<PageTurn>
    val volumeKeysSetting: ViewerSettingDefinition<Boolean>
    val invertVolumeKeysSetting: ViewerSettingDefinition<Boolean>
    val themeSetting: ViewerSettingDefinition<BookDocumentReaderTheme>

    /** Whether a book's own colours, boxes and borders show, kept readable on the theme. */
    val publisherStylesSetting: ViewerSettingDefinition<Boolean>

    /** The profile's saved colours, offered as extra themes after the presets. */
    val savedColors: Preference<List<BookDocumentReaderTheme.Custom>>

    /** The profile's rules hiding or replacing text in book chapters, applied as each chapter opens. */
    val textRules: Preference<List<BookTextRule>>

    /** Where the reader shows each of its tools, for every book and reading mode. */
    val toolLayout: Preference<ViewerToolLayout<BookReaderTool>>
    val textSizeSetting: ViewerSettingDefinition<Int>
    val lineSpacingSetting: ViewerSettingDefinition<BookDocumentLineSpacing>
    val paragraphSpacingSetting: ViewerSettingDefinition<BookDocumentParagraphSpacing>
    val firstLineIndentSetting: ViewerSettingDefinition<BookDocumentFirstLineIndent>
    val letterSpacingSetting: ViewerSettingDefinition<BookDocumentLetterSpacing>
    val textWeightSetting: ViewerSettingDefinition<BookDocumentTextWeight>
    val wordSpacingSetting: ViewerSettingDefinition<BookDocumentWordSpacing>
    val marginsSetting: ViewerSettingDefinition<BookDocumentMargins>
    val hyphenationSetting: ViewerSettingDefinition<Boolean>
    val readingsSetting: ViewerSettingDefinition<Boolean>
    val writingSetting: ViewerSettingDefinition<BookDocumentWriting>
    val textAlignmentSetting: ViewerSettingDefinition<BookDocumentTextAlignment>
    val fontSetting: ViewerSettingDefinition<BookDocumentReaderFont>
    val keepScreenAliveSetting: ViewerSettingDefinition<Boolean>
    val showStatusBarSetting: ViewerSettingDefinition<Boolean>
    val showTimeAndBatterySetting: ViewerSettingDefinition<Boolean>
    val showNavigationBarSetting: ViewerSettingDefinition<Boolean>
    val showTextSelectionMenuSetting: ViewerSettingDefinition<Boolean>
    val showReadingProgressSetting: ViewerSettingDefinition<Boolean>
    val readingProgressStyleSetting: ViewerSettingDefinition<BookDocumentReaderProgressStyle>
    val chapterTransitionModeSetting: ViewerSettingDefinition<ChapterTransitionMode>

    override suspend fun turnsRightToLeft(entryId: Long, binder: ViewerSettingBinder): Boolean =
        binder.resolve(readingModeSetting, entryId).effectiveValue == BookDocumentReadingMode.PAGED_RTL

    companion object {
        const val SURFACE_ID = "builtin.book.document"

        /** The key app-level profile migrations convert the earlier switch to. */
        const val PAGE_TURN_PREFERENCE_KEY = "book_document_reader_page_turn"
        const val DEFAULT_KEEP_SCREEN_ALIVE = true
        const val DEFAULT_TEXT_SIZE_PERCENT = 100
        const val MIN_TEXT_SIZE_PERCENT = 80
        const val MAX_TEXT_SIZE_PERCENT = 200
        const val TEXT_SIZE_STEP_PERCENT = 10

        val TEXT_SIZE_RANGE = MIN_TEXT_SIZE_PERCENT..MAX_TEXT_SIZE_PERCENT

        fun isValidTextSizePercent(value: Int): Boolean = value in TEXT_SIZE_RANGE
    }
}
