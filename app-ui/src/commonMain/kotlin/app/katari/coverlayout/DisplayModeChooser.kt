package app.katari.coverlayout

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import app.katari.presentation.kit.control.PictureChoiceTile
import app.katari.presentation.kit.list.ChoiceTileGrid
import app.katari.presentation.kit.list.RowGroupHeader
import dev.icerock.moko.resources.StringResource
import tachiyomi.core.common.preference.Preference
import tachiyomi.domain.library.model.LibraryDisplayMode
import tachiyomi.i18n.*
import tachiyomi.presentation.core.i18n.stringResource

/** Display modes as small drawings of the layout they produce, so the names don't have to be decoded. */
@Composable
internal fun DisplayModeChooser(
    selectedMode: LibraryDisplayMode,
    onModeSelected: (LibraryDisplayMode) -> Unit,
    setting: Preference<*>,
) {
    Column {
        RowGroupHeader(stringResource(MR.strings.action_display_mode), setting = setting)
        ChoiceTileGrid(DisplayModes) { mode ->
            DisplayModeChoice(mode = mode, selected = selectedMode == mode, onClick = { onModeSelected(mode) })
        }
    }
}

/** The grids, then the rest, so a chooser of two lines gives each its own. */
internal val DisplayModes = listOf(
    LibraryDisplayMode.CompactGrid,
    LibraryDisplayMode.ComfortableGrid,
    LibraryDisplayMode.CoverOnlyGrid,
    LibraryDisplayMode.ComfortableList,
    LibraryDisplayMode.List,
    LibraryDisplayMode.Shelf,
)

@Composable
private fun DisplayModeChoice(mode: LibraryDisplayMode, selected: Boolean, onClick: () -> Unit) {
    PictureChoiceTile(label = stringResource(mode.labelRes), selected = selected, onClick = onClick) {
        DisplayModePreview(mode)
    }
}

internal val LibraryDisplayMode.labelRes: StringResource
    get() = when (this) {
        LibraryDisplayMode.CompactGrid -> MR.strings.action_display_grid
        LibraryDisplayMode.ComfortableGrid -> MR.strings.action_display_comfortable_grid
        LibraryDisplayMode.ComfortableList -> MR.strings.action_display_comfortable_list
        LibraryDisplayMode.CoverOnlyGrid -> MR.strings.action_display_cover_only_grid
        LibraryDisplayMode.List -> MR.strings.action_display_list
        LibraryDisplayMode.Shelf -> MR.strings.action_display_shelf
    }
