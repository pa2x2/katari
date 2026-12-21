package app.katari.entry.interactions.book.document.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.book.document.reader.font.BookDocumentReaderFonts
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.BookDocumentTextWeight
import app.katari.entry.interactions.reader.settings.BookDocumentWriting
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** The book reader's Appearance tab: the page's colours and the book's own styles. */
@Composable
internal fun BookDocumentReaderAppearancePage(bindings: BookDocumentReaderSettingBindings) {
    BookDocumentReaderThemeSettings(bindings)
}

/** The book reader's Text tab: the text's size, face and weight, and how it is set on the page. */
@Composable
internal fun BookDocumentReaderTextPage(
    bindings: BookDocumentReaderSettingBindings,
    fonts: BookDocumentReaderFonts,
) {
    RowGroup {
        row { BookDocumentReaderTextSizeSettings(bindings.textSize) }
        row { BookDocumentReaderFontSettings(bindings.font, fonts) }
    }
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_text_weight),
        binding = bindings.textWeight,
        values = BookDocumentTextWeight.entries,
        label = { stringResource(it.stringRes) },
    )
    BookDocumentReaderTypographySettings(bindings)
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_book_document_reader_writing),
        binding = bindings.writing,
        values = BookDocumentWriting.entries,
        label = { stringResource(it.stringRes) },
    )
    RowGroup {
        row {
            ViewerSettingToggleRow(
                title = stringResource(MR.strings.pref_book_document_reader_hyphenation),
                binding = bindings.hyphenation,
                subtitle = stringResource(MR.strings.pref_book_document_reader_hyphenation_summary),
            )
        }
        row {
            ViewerSettingToggleRow(
                title = stringResource(MR.strings.pref_book_document_reader_readings),
                binding = bindings.readings,
                subtitle = stringResource(MR.strings.pref_book_document_reader_readings_summary),
            )
        }
    }
}

/**
 * The book reader's Controls tab: what turns its pages and the menu over selected text, each where [deviceControls]
 * says the platform has it. [sharedRows], the panel's own rows for the tab, end its group.
 */
@Composable
internal fun BookDocumentReaderControlsPage(
    bindings: BookDocumentReaderSettingBindings,
    deviceControls: ViewerDeviceControls,
    sharedRows: RowGroupScope.() -> Unit,
) {
    val mode by bindings.readingMode.state.collectAsState()
    val turnsPages = mode.effectiveValue != BookDocumentReadingMode.SCROLL
    if (turnsPages) BookDocumentReaderTapZoneSettings(bindings, mode.effectiveValue)
    RowGroup {
        if (turnsPages && deviceControls.volumeKeys) bookDocumentReaderVolumeKeyRows(bindings)
        if (deviceControls.textSelectionToolbar) {
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.pref_book_document_reader_show_text_selection_menu),
                    bindings.showTextSelectionMenu,
                )
            }
        }
        sharedRows()
    }
}

/**
 * The book reader's Screen tab: the device around the page and what the reader shows on it. [progressStyleAvailable]
 * is whether the reading mode offers progress styles; only scrolling does. Rows for what [deviceControls] says the
 * platform lacks are left out. [sharedRows], the readers' shared settings for the tab, end it in a group of their own.
 */
@Composable
internal fun BookDocumentReaderScreenPage(
    bindings: BookDocumentReaderSettingBindings,
    progressStyleAvailable: Boolean,
    deviceControls: ViewerDeviceControls,
    sharedRows: RowGroupScope.() -> Unit,
) {
    RowGroup {
        row {
            ViewerSettingToggleRow(
                stringResource(MR.strings.pref_book_document_reader_keep_screen_alive),
                bindings.keepScreenAlive,
            )
        }
        if (deviceControls.systemBars) {
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.pref_reader_show_status_bar),
                    bindings.showStatusBar,
                )
            }
        }
        row {
            BookDocumentReaderTimeAndBatterySettings(
                binding = bindings.showTimeAndBattery,
                statusBarBinding = bindings.showStatusBar.takeIf { deviceControls.systemBars },
            )
        }
        if (deviceControls.systemBars) {
            row {
                ViewerSettingToggleRow(
                    stringResource(MR.strings.pref_reader_show_navigation_bar),
                    bindings.showNavigationBar,
                )
            }
        }
        row {
            ViewerSettingToggleRow(
                stringResource(MR.strings.pref_book_document_reader_show_reading_progress),
                bindings.showReadingProgress,
            )
        }
    }
    BookDocumentReaderProgressStyleSettings(
        showProgressBinding = bindings.showReadingProgress,
        styleBinding = bindings.readingProgressStyle,
        available = progressStyleAvailable,
    )
    RowGroup(content = sharedRows)
}
