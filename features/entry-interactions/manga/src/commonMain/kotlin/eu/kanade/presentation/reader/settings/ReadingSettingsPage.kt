package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.ui.binding.defaultTag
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
    val readingMode by settings.readingMode.state.collectAsState()
    ChipsRow(
        title = stringResource(MR.strings.pref_category_reading_mode),
        setting = settings.readingMode.definition.profilePreference,
    ) {
        ReadingMode.choices.forEach {
            FilterChip(
                selected = it.flagValue == readingMode.effectiveValue,
                onClick = { screenModel.onChangeReadingMode(it) },
                label = stringResource(it.stringRes),
                tag = readingMode.defaultTag(it.flagValue),
            )
        }
    }

    val effectiveReadingMode by screenModel.effectiveReadingMode.collectAsState()
    if (effectiveReadingMode.type == ReadingMode.ViewerType.Pager && effectiveReadingMode != ReadingMode.VERTICAL) {
        ViewerSettingChipsRow(
            title = stringResource(MR.strings.pref_reader_pages),
            binding = settings.pagerPageLayout,
            values = ReaderPageLayout.entries,
            label = { stringResource(it.stringRes) },
        )
    }

    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_chapter_transition),
        binding = settings.chapterTransition,
        values = ChapterTransitionMode.entries,
        label = { stringResource(it.titleRes) },
    )

    RowGroup {
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_page_transitions), settings.pageTransitions) }
        sharedRows()
    }
}
