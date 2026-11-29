package app.katari.entry.interactions.book.document.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.book.document.reader.font.BookDocumentReaderFonts
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.viewer.settings.ui.device.ViewerDeviceControls
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupGap

/** The book reader's Appearance tab: its colours, text and how the text is set on the page. */
@Composable
internal fun BookDocumentReaderAppearancePage(
    bindings: BookDocumentReaderSettingBindings,
    fonts: BookDocumentReaderFonts,
) {
    BookDocumentReaderThemeSettings(bindings)
    RowGroupGap()
    RowGroup {
        row { BookDocumentReaderTextSizeSettings(bindings.textSize) }
        row { BookDocumentReaderFontSettings(bindings.font, fonts) }
    }
    BookDocumentReaderTypographySettings(bindings)
}

/**
 * The book reader's Controls tab: what turns its pages and the menu over selected text, each where [deviceControls]
 * says the platform has it.
 */
@Composable
internal fun BookDocumentReaderControlsPage(
    bindings: BookDocumentReaderSettingBindings,
    deviceControls: ViewerDeviceControls,
) {
    val mode by bindings.readingMode.state.collectAsState()
    val turnsPages = mode.effectiveValue != BookDocumentReadingMode.SCROLL
    if (turnsPages) BookDocumentReaderTapZoneSettings(bindings)
    RowGroup {
        if (turnsPages && deviceControls.volumeKeys) bookDocumentReaderVolumeKeyRows(bindings)
        if (deviceControls.textSelectionToolbar) {
            row { BookDocumentReaderTextSelectionMenuSettings(bindings.showTextSelectionMenu) }
        }
    }
}

/**
 * The book reader's Screen tab: the device around the page and what the reader shows on it. [progressStyleAvailable]
 * is whether the reading mode offers progress styles; only scrolling does. Rows for what [deviceControls] says the
 * platform lacks are left out.
 */
@Composable
internal fun BookDocumentReaderScreenPage(
    bindings: BookDocumentReaderSettingBindings,
    progressStyleAvailable: Boolean,
    deviceControls: ViewerDeviceControls,
) {
    RowGroup {
        row { BookDocumentReaderScreenAliveSettings(bindings.keepScreenAlive) }
        if (deviceControls.systemBars) row { BookDocumentReaderStatusBarSettings(bindings.showStatusBar) }
        row {
            BookDocumentReaderTimeAndBatterySettings(
                binding = bindings.showTimeAndBattery,
                statusBarBinding = bindings.showStatusBar.takeIf { deviceControls.systemBars },
            )
        }
        if (deviceControls.systemBars) row { BookDocumentReaderNavigationBarSettings(bindings.showNavigationBar) }
        row { BookDocumentReaderShowProgressSetting(bindings.showReadingProgress) }
    }
    BookDocumentReaderProgressStyleSettings(
        showProgressBinding = bindings.showReadingProgress,
        styleBinding = bindings.readingProgressStyle,
        available = progressStyleAvailable,
    )
}
