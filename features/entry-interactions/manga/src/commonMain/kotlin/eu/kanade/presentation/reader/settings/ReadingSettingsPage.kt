package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.chip.FilterChip
import app.katari.presentation.kit.list.ChipsRow
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The comic's Reading tab: how its pages follow each other, and how one chapter leads to the next. [sharedRows], the
 * readers' shared settings for the tab, end its last group.
 */
@Composable
internal fun ColumnScope.ReadingSettingsPage(
    screenModel: ReaderSettingsScreenModel,
    sharedRows: RowGroupScope.() -> Unit,
) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    val readingMode by screenModel.readingModeFlow.collectAsState()
    ChipsRow(
        title = stringResource(MR.strings.pref_category_reading_mode),
        setting = settings.readingMode.definition.profilePreference,
    ) {
        ReadingMode.entries.map {
            FilterChip(
                selected = it == readingMode,
                onClick = { screenModel.onChangeReadingMode(it) },
                label = stringResource(it.stringRes),
            )
        }
    }

    val effectiveReadingMode by screenModel.effectiveReadingMode.collectAsState()
    if (effectiveReadingMode.type == ReadingMode.ViewerType.Pager && effectiveReadingMode != ReadingMode.VERTICAL) {
        val pageLayout by settings.pagerPageLayout.state.collectAsState()
        ChipsRow(
            title = stringResource(MR.strings.pref_reader_pages),
            setting = settings.pagerPageLayout.definition.profilePreference,
        ) {
            ReaderPageLayout.entries.forEach { value ->
                FilterChip(
                    selected = pageLayout.effectiveValue == value,
                    onClick = { scope.launch { settings.pagerPageLayout.updateEntry(value) } },
                    label = stringResource(value.stringRes),
                )
            }
        }
    }

    val chapterTransitionMode by settings.chapterTransition.state.collectAsState()
    ChipsRow(
        title = stringResource(MR.strings.pref_chapter_transition),
        setting = settings.chapterTransition.definition.profilePreference,
    ) {
        ChapterTransitionMode.entries.forEach { mode ->
            FilterChip(
                selected = chapterTransitionMode.effectiveValue == mode,
                onClick = { scope.launch { settings.chapterTransition.updateEntry(mode) } },
                label = stringResource(mode.titleRes),
            )
        }
    }

    RowGroup {
        row { BindingToggleRow(stringResource(MR.strings.pref_page_transitions), settings.pageTransitions) }
        sharedRows()
    }
}
