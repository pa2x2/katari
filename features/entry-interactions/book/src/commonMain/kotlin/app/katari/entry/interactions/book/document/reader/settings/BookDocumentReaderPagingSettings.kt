package app.katari.entry.interactions.book.document.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.viewer.chrome.ui.tap.readerTapInversionLabels
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingTiles
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.ui.tap.ReaderTapZoneSettings
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.control.ChoiceIconPicture
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupNote
import app.katari.presentation.kit.list.RowGroupScope
import app.katari.presentation.kit.list.ToggleRow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The book reader's Reading tab: the reading mode, pages side by side, how one chapter leads to the next and how
 * pages turn. [sharedRows], the readers' shared settings for the tab, end its last group.
 */
@Composable
internal fun BookDocumentReaderPagingSettings(
    bindings: BookDocumentReaderSettingBindings,
    sharedRows: RowGroupScope.() -> Unit,
) {
    val mode by bindings.readingMode.state.collectAsState()
    val verticalText by bindings.verticalText.collectAsState()
    ViewerSettingTiles(
        title = stringResource(MR.strings.pref_category_reading_mode),
        binding = bindings.readingMode,
        values = BookDocumentReadingMode.entries,
        label = { stringResource(it.stringRes) },
        // Vertical text turns every paged mode right to left
        applies = { !verticalText || it == BookDocumentReadingMode.SCROLL || it == BookDocumentReadingMode.PAGED_RTL },
        picture = { ChoiceIconPicture(it.icon) },
    )
    if (verticalText) RowGroupNote(stringResource(MR.strings.book_document_reader_vertical_turns_right_to_left))
    if (mode.effectiveValue.isHorizontallyPaged) {
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_reader_pages),
            binding = bindings.pageLayout,
            values = ReaderPageLayout.entries,
            label = { stringResource(it.stringRes) },
        )
    }
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_chapter_transition),
        binding = bindings.chapterTransitionMode,
        values = ChapterTransitionMode.entries,
        label = { stringResource(it.titleRes) },
    )
    if (mode.effectiveValue != BookDocumentReadingMode.SCROLL) {
        val pageTurn by bindings.pageTurn.state.collectAsState()
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_page_turn),
            binding = bindings.pageTurn,
            values = PageTurn.entries,
            label = { stringResource(it.titleRes) },
            supportingText = stringResource(MR.strings.pref_page_turn_book_sideways_only).takeIf {
                pageTurn.effectiveValue == PageTurn.BOOK && !mode.effectiveValue.isHorizontallyPaged
            },
        )
    }
    RowGroup {
        sharedRows()
    }
}

/** The tap zones that turn the book's pages, which only a reading mode that turns pages rather than scrolls has. */
@Composable
internal fun BookDocumentReaderTapZoneSettings(
    bindings: BookDocumentReaderSettingBindings,
    mode: BookDocumentReadingMode,
) {
    ReaderTapZoneSettings(
        zones = bindings.tapZones,
        inversion = bindings.tapInversion,
        inversionValues = readerTapInversionLabels.indices.toList(),
        vertical = mode == BookDocumentReadingMode.PAGED_VERTICAL,
    )
}

/** The rows that turn the book's pages with the volume keys, for a reading mode that turns pages. */
internal fun RowGroupScope.bookDocumentReaderVolumeKeyRows(bindings: BookDocumentReaderSettingBindings) {
    row { ViewerSettingToggleRow(stringResource(MR.strings.pref_read_with_volume_keys), bindings.volumeKeys) }
    row {
        ViewerSettingToggleRow(
            stringResource(MR.strings.pref_read_with_volume_keys_inverted),
            bindings.invertVolumeKeys,
        )
    }
}
