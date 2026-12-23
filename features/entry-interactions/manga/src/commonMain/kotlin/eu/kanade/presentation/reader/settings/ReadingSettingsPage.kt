package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingTiles
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingToggleRow
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.control.ChoiceIconPicture
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import app.katari.presentation.kit.list.SliderRow
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
import kotlinx.coroutines.launch
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/**
 * The comic's Reading tab: how its pages follow each other, how one chapter leads to the next, the music chapters
 * play, [sharedRows], the readers' shared settings for the tab, and which chapters reading skips.
 */
@Composable
internal fun ColumnScope.ReadingSettingsPage(
    screenModel: ReaderSettingsScreenModel,
    sharedRows: RowGroupScope.() -> Unit,
) {
    val settings = screenModel.settings
    ViewerSettingTiles(
        title = stringResource(MR.strings.pref_category_reading_mode),
        binding = settings.readingMode,
        values = ReadingMode.choices.map { it.flagValue },
        label = { stringResource(ReadingMode.fromPreference(it).stringRes) },
        onSelect = { screenModel.onChangeReadingMode(ReadingMode.fromPreference(it)) },
        picture = { ChoiceIconPicture(ReadingMode.fromPreference(it).icon) },
    )

    val effectiveReadingMode by screenModel.effectiveReadingMode.collectAsState()
    val pagedSideways =
        effectiveReadingMode.type == ReadingMode.ViewerType.Pager && effectiveReadingMode != ReadingMode.VERTICAL
    if (pagedSideways) {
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

    val pageTurn by settings.pageTurn.state.collectAsState()
    ViewerSettingChipsRow(
        title = stringResource(MR.strings.pref_page_turn),
        binding = settings.pageTurn,
        values = PageTurn.entries,
        label = { stringResource(it.titleRes) },
        supportingText = stringResource(MR.strings.pref_page_turn_book_sideways_only).takeIf {
            pageTurn.effectiveValue == PageTurn.BOOK && !pagedSideways
        },
    )

    RowGroup {
        row {
            ViewerSettingToggleRow(
                title = stringResource(MR.strings.pref_chapter_music),
                binding = settings.chapterMusic,
                subtitle = stringResource(MR.strings.pref_chapter_music_summary),
            )
        }
        row { MusicVolumeRow(screenModel) }
        sharedRows()
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_skip_read_chapters), settings.skipRead) }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_skip_filtered_chapters), settings.skipFiltered) }
        row { ViewerSettingToggleRow(stringResource(MR.strings.pref_skip_dupe_chapters), settings.skipDuplicate) }
    }
}

@Composable
private fun MusicVolumeRow(screenModel: ReaderSettingsScreenModel) {
    val settings = screenModel.settings
    val scope = rememberCoroutineScope()
    val volume by settings.musicVolume.state.collectAsState()
    SliderRow(
        title = stringResource(MR.strings.pref_music_volume),
        value = volume.effectiveValue,
        valueRange = 0..100,
        steps = 19,
        valueText = stringResource(MR.strings.percent, volume.effectiveValue),
        onValueChange = { value -> scope.launch { settings.musicVolume.updateEntry(value) } },
        setting = settings.musicVolume.definition.profilePreference,
    )
}
