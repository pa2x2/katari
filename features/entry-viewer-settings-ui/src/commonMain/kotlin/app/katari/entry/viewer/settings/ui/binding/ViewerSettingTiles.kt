package app.katari.entry.viewer.settings.ui.binding

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import app.katari.entry.viewer.settings.ViewerSettingBinding
import app.katari.entry.viewer.settings.updateEntry
import app.katari.presentation.kit.control.PictureChoiceTile
import app.katari.presentation.kit.list.ChoiceTileGrid
import app.katari.presentation.kit.list.RowGroupHeader
import kotlinx.coroutines.launch

/**
 * [values] of [binding] as pictures in a viewer's settings, such as tap-zone layouts or reading modes, where a pick is
 * the open entry's own value; the value without one is tagged "default", as its chip would be. [onSelect] makes the
 * pick where more than the setting follows it, such as the comic reader rebuilding its viewer for a reading mode.
 * [onLongClick] gives what a long press on a value does, or null where it does nothing, such as editing saved colours.
 * [applies] says whether a value applies right now; one that doesn't is dimmed but can still be picked.
 */
@Composable
fun <T> ViewerSettingTiles(
    title: String,
    binding: ViewerSettingBinding<T>,
    values: List<T>,
    label: @Composable (T) -> String,
    onSelect: suspend (T) -> Unit = { binding.updateEntry(it) },
    onLongClick: (T) -> (() -> Unit)? = { null },
    applies: (T) -> Boolean = { true },
    picture: @Composable (T) -> Unit,
) {
    val state by binding.state.collectAsState()
    val scope = rememberCoroutineScope()
    Column {
        RowGroupHeader(title, setting = binding.definition.profilePreference)
        ChoiceTileGrid(values) { value ->
            PictureChoiceTile(
                label = label(value),
                selected = state.effectiveValue == value,
                onClick = { scope.launch { onSelect(value) } },
                tag = state.defaultTag(value),
                onLongClick = onLongClick(value),
                applies = applies(value),
                picture = { picture(value) },
            )
        }
    }
}
