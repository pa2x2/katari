package app.katari.entry.interactions.book.document.reader.settings

import app.katari.entry.interactions.book.publication.BookReadingDirection
import app.katari.entry.interactions.book.reader.translation.BookAutomaticTranslationPreferences
import app.katari.entry.interactions.reader.settings.BookDocumentFirstLineIndent
import app.katari.entry.interactions.reader.settings.BookDocumentLetterSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentLineSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentMargins
import app.katari.entry.interactions.reader.settings.BookDocumentParagraphSpacing
import app.katari.entry.interactions.reader.settings.BookDocumentReaderFont
import app.katari.entry.interactions.reader.settings.BookDocumentReaderTheme
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.BookDocumentTextAlignment
import app.katari.entry.interactions.reader.settings.BookDocumentWordSpacing
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.viewer.settings.ViewerSettingBinder
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.shared.ReaderSharedSettingId
import app.katari.entry.viewer.settings.shared.StandardReaderSharedSettingIds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import tachiyomi.core.common.preference.Preference

internal class BookDocumentReaderSettingBindings private constructor(
    val readingMode: ViewerSettingBinding<BookDocumentReadingMode>,
    val pageLayout: ViewerSettingBinding<ReaderPageLayout>,
    val tapZones: ViewerSettingBinding<Int>,
    val tapInversion: ViewerSettingBinding<Int>,
    val animatePages: ViewerSettingBinding<Boolean>,
    val volumeKeys: ViewerSettingBinding<Boolean>,
    val invertVolumeKeys: ViewerSettingBinding<Boolean>,
    val theme: ViewerSettingBinding<BookDocumentReaderTheme>,
    val savedColors: Preference<List<BookDocumentReaderTheme.Custom>>,
    val publisherStyles: ViewerSettingBinding<Boolean>,
    val textSize: ViewerSettingBinding<Int>,
    val font: ViewerSettingBinding<BookDocumentReaderFont>,
    val lineSpacing: ViewerSettingBinding<BookDocumentLineSpacing>,
    val paragraphSpacing: ViewerSettingBinding<BookDocumentParagraphSpacing>,
    val firstLineIndent: ViewerSettingBinding<BookDocumentFirstLineIndent>,
    val letterSpacing: ViewerSettingBinding<BookDocumentLetterSpacing>,
    val wordSpacing: ViewerSettingBinding<BookDocumentWordSpacing>,
    val margins: ViewerSettingBinding<BookDocumentMargins>,
    val hyphenation: ViewerSettingBinding<Boolean>,
    val readings: ViewerSettingBinding<Boolean>,
    val textAlignment: ViewerSettingBinding<BookDocumentTextAlignment>,
    val keepScreenAlive: ViewerSettingBinding<Boolean>,
    val showStatusBar: ViewerSettingBinding<Boolean>,
    val showTimeAndBattery: ViewerSettingBinding<Boolean>,
    val showNavigationBar: ViewerSettingBinding<Boolean>,
    val showTextSelectionMenu: ViewerSettingBinding<Boolean>,
    val showReadingProgress: ViewerSettingBinding<Boolean>,
    val readingProgressStyle: ViewerSettingBinding<BookDocumentReaderProgressStyle>,
    val chapterTransitionMode: ViewerSettingBinding<ChapterTransitionMode>,
    val sharedSettings: Map<ReaderSharedSettingId, ViewerSettingBinding<Boolean>>,
) {
    val prepareNextChapter: ViewerSettingBinding<Boolean>
        get() = sharedSettings.getValue(StandardReaderSharedSettingIds.NextChapterPreparation)

    val automaticTranslation: ViewerSettingBinding<Boolean>
        get() = sharedSettings.getValue(BookAutomaticTranslationPreferences.AUTOMATIC_SELECTION_SETTING_ID)

    /** The reader's own settings the open book can keep values of its own for, which leave out the shared ones. */
    val entryBindings: List<ViewerSettingBinding<*>> = listOf(
        readingMode,
        pageLayout,
        tapZones,
        tapInversion,
        animatePages,
        volumeKeys,
        invertVolumeKeys,
        theme,
        publisherStyles,
        textSize,
        font,
        lineSpacing,
        paragraphSpacing,
        firstLineIndent,
        letterSpacing,
        wordSpacing,
        margins,
        hyphenation,
        readings,
        textAlignment,
        keepScreenAlive,
        showStatusBar,
        showTimeAndBattery,
        showNavigationBar,
        showTextSelectionMenu,
        showReadingProgress,
        readingProgressStyle,
        chapterTransitionMode,
    )

    companion object {
        /** [bookDirection] is the page direction the open book declares; see [BookDocumentBookReadingMode]. */
        suspend fun create(
            provider: BookDocumentReaderSettingsProvider,
            binder: ViewerSettingBinder,
            entryId: Long,
            bookDirection: StateFlow<BookReadingDirection?>,
            scope: CoroutineScope,
        ): BookDocumentReaderSettingBindings {
            val entryBinder = binder.initializeEntry(entryId)
            return BookDocumentReaderSettingBindings(
                readingMode = BookDocumentBookReadingMode(
                    entryBinder.bind(provider.readingModeSetting),
                    bookDirection,
                    scope,
                ),
                pageLayout = entryBinder.bind(provider.pageLayoutSetting),
                tapZones = entryBinder.bind(provider.tapZonesSetting),
                tapInversion = entryBinder.bind(provider.tapInversionSetting),
                animatePages = entryBinder.bind(provider.animatePagesSetting),
                volumeKeys = entryBinder.bind(provider.volumeKeysSetting),
                invertVolumeKeys = entryBinder.bind(provider.invertVolumeKeysSetting),
                theme = entryBinder.bind(provider.themeSetting),
                savedColors = provider.savedColors,
                publisherStyles = entryBinder.bind(provider.publisherStylesSetting),
                textSize = entryBinder.bind(provider.textSizeSetting),
                font = entryBinder.bind(provider.fontSetting),
                lineSpacing = entryBinder.bind(provider.lineSpacingSetting),
                paragraphSpacing = entryBinder.bind(provider.paragraphSpacingSetting),
                firstLineIndent = entryBinder.bind(provider.firstLineIndentSetting),
                letterSpacing = entryBinder.bind(provider.letterSpacingSetting),
                wordSpacing = entryBinder.bind(provider.wordSpacingSetting),
                margins = entryBinder.bind(provider.marginsSetting),
                hyphenation = entryBinder.bind(provider.hyphenationSetting),
                readings = entryBinder.bind(provider.readingsSetting),
                textAlignment = entryBinder.bind(provider.textAlignmentSetting),
                keepScreenAlive = entryBinder.bind(provider.keepScreenAliveSetting),
                showStatusBar = entryBinder.bind(provider.showStatusBarSetting),
                showTimeAndBattery = entryBinder.bind(provider.showTimeAndBatterySetting),
                showNavigationBar = entryBinder.bind(provider.showNavigationBarSetting),
                showTextSelectionMenu = entryBinder.bind(provider.showTextSelectionMenuSetting),
                showReadingProgress = entryBinder.bind(provider.showReadingProgressSetting),
                readingProgressStyle = entryBinder.bind(provider.readingProgressStyleSetting),
                chapterTransitionMode = entryBinder.bind(provider.chapterTransitionModeSetting),
                sharedSettings = provider.sharedSettingDefinitions.mapValues { (_, definition) ->
                    entryBinder.bind(definition)
                },
            )
        }
    }
}
