package eu.kanade.presentation.reader.settings

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import app.katari.entry.interactions.reader.settings.ChapterTransitionMode
import app.katari.entry.interactions.reader.settings.PageTurn
import app.katari.entry.interactions.reader.settings.ReaderPageLayout
import app.katari.entry.interactions.reader.settings.ReadingMode
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingChipsRow
import app.katari.entry.viewer.settings.ui.binding.ViewerSettingTiles
import app.katari.presentation.kit.control.ChoiceIconPicture
import app.katari.presentation.kit.list.RowGroup
import app.katari.presentation.kit.list.RowGroupScope
import eu.kanade.tachiyomi.ui.reader.setting.ReaderSettingsScreenModel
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
        sharedRows()
    }
}
