package app.katari.entry.interactions.book.document.reader.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.BookDocumentReadingMode
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.viewer.chrome.ui.tap.ReaderTapZoneSettings
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import app.katari.presentation.kit.list.ToggleRow
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The book reader's Reading tab: the reading mode, pages side by side, how one chapter leads to the next and whether
 * turning pages animates. [sharedRows], the readers' shared settings for the tab, end its last group.
 */
@Composable
internal fun BookDocumentReaderPagingSettings(
    bindings: BookDocumentReaderSettingBindings,
    sharedRows: RowGroupScope.() -> Unit,
) {
    val mode by bindings.readingMode.state.collectAsState()
    val pageLayout by bindings.pageLayout.state.collectAsState()
    val scope = rememberCoroutineScope()
    ChipsRow(
        title = stringResource(MR.strings.pref_category_reading_mode),
        setting = bindings.readingMode.definition.profilePreference,
    ) {
        BookDocumentReadingMode.entries.forEach { value ->
            FilterChip(
                label = stringResource(value.stringRes),
                selected = mode.effectiveValue == value,
                onClick = { scope.launch { bindings.readingMode.updateEntry(value) } },
            )
        }
    }
    if (mode.effectiveValue.isHorizontallyPaged) {
        ChipsRow(
            title = stringResource(MR.strings.pref_reader_pages),
            setting = bindings.pageLayout.definition.profilePreference,
        ) {
            ReaderPageLayout.entries.forEach { value ->
                FilterChip(
                    label = stringResource(value.stringRes),
                    selected = pageLayout.effectiveValue == value,
                    onClick = { scope.launch { bindings.pageLayout.updateEntry(value) } },
                )
            }
        }
    }
    BookDocumentReaderChapterTransitionSettings(bindings.chapterTransitionMode)
    RowGroup {
        if (mode.effectiveValue != BookDocumentReadingMode.SCROLL) {
            row { PagingToggle(bindings.animatePages, stringResource(MR.strings.pref_page_transitions)) }
        }
        sharedRows()
    }
}

/** The tap zones that turn the book's pages, which only a reading mode that turns pages rather than scrolls has. */
@Composable
internal fun BookDocumentReaderTapZoneSettings(bindings: BookDocumentReaderSettingBindings) {
    val zones by bindings.tapZones.state.collectAsState()
    val inversion by bindings.tapInversion.state.collectAsState()
    val scope = rememberCoroutineScope()
    ReaderTapZoneSettings(
        zones.effectiveValue,
        { scope.launch { bindings.tapZones.updateEntry(it) } },
        inversion.effectiveValue,
        { scope.launch { bindings.tapInversion.updateEntry(it) } },
        zonesSetting = bindings.tapZones.definition.profilePreference,
        inversionSetting = bindings.tapInversion.definition.profilePreference,
    )
}

/** The rows that turn the book's pages with the volume keys, for a reading mode that turns pages. */
internal fun RowGroupScope.bookDocumentReaderVolumeKeyRows(bindings: BookDocumentReaderSettingBindings) {
    row { PagingToggle(bindings.volumeKeys, stringResource(MR.strings.pref_read_with_volume_keys)) }
    row { PagingToggle(bindings.invertVolumeKeys, stringResource(MR.strings.pref_read_with_volume_keys_inverted)) }
}

@Composable
private fun PagingToggle(binding: ViewerSettingBinding<Boolean>, label: String) {
    val state by binding.state.collectAsState()
    val scope = rememberCoroutineScope()
    ToggleRow(
        title = label,
        checked = state.effectiveValue,
        onCheckedChange = { scope.launch { binding.updateEntry(it) } },
        setting = binding.definition.profilePreference,
    )
}
